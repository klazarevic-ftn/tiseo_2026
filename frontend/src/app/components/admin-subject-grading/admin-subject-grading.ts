import { DatePipe } from '@angular/common';
import {
  Component,
  computed,
  DestroyRef,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { TabsModule } from 'primeng/tabs';
import { finalize, forkJoin, map, of, switchMap } from 'rxjs';
import { Modal } from '../modal/modal';
import { Grading, type Assessment, type ExamAttemptRow } from '../../services/grading';
import { Scheduling } from '../../services/scheduling';
import { TableModule } from 'primeng/table';

interface CourseworkRow {
  assessment: Assessment;
  saved: number | null;
  points: number | null;
}

interface RegisteredAttempt {
  examId: number;
  startTime: string;
  row: ExamAttemptRow;
}

@Component({
  selector: 'app-admin-subject-grading',
  imports: [Modal, DatePipe, FormsModule, ButtonModule, TabsModule, TableModule],
  templateUrl: './admin-subject-grading.html',
})
export class AdminSubjectGrading implements OnInit {
  private grading = inject(Grading);
  private scheduling = inject(Scheduling);
  private destroyRef = inject(DestroyRef);

  studentId = input.required<number>();
  subjectId = input.required<number>();
  subjectName = input.required<string>();

  closed = output<void>();
  published = output<void>();

  coursework = signal<CourseworkRow[]>([]);
  examAssessments = signal<Assessment[]>([]);
  attempts = signal<RegisteredAttempt[]>([]);

  selectedExamId = signal<number | null>(null);
  examAssessmentId = signal<number | null>(null);
  examPoints = signal<number | null>(null);

  courseworkLoading = signal(true);
  attemptsLoading = signal(true);
  courseworkError = signal('');
  attemptsError = signal('');
  actionError = signal('');
  message = signal('');
  saving = signal(false);

  labels = {
    PROJECT: 'Projekat',
    PRESENTATION: 'Prezentacija',
    PAPER: 'Rad',
    TEST: 'Kolokvijum',
    EXAM: 'Ispit',
  };

  courseworkChanged = computed(() => this.coursework().filter((row) => row.points !== row.saved));

  activeAttempt = computed(() =>
    this.attempts().find((attempt) => attempt.examId === this.selectedExamId()),
  );

  examAssessment = computed(() => {
    const id = this.activeAttempt()?.row.assessmentId ?? this.examAssessmentId();
    return this.examAssessments().find((assessment) => assessment.id === id);
  });

  canPublish = computed(() => {
    const row = this.activeAttempt()?.row;

    return (
      !!row &&
      row.attemptId !== null &&
      row.points !== null &&
      this.examPoints() === row.points &&
      !this.courseworkLoading() &&
      !this.courseworkError() &&
      this.courseworkChanged().length === 0 &&
      !this.saving()
    );
  });

  ngOnInit(): void {
    this.loadCoursework();
    this.loadAttempts();
  }

  private loadCoursework(): void {
    forkJoin({
      assessments: this.grading.getAssessments(this.subjectId()),
      results: this.grading.getStudentAssessments(this.studentId(), this.subjectId()),
    })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.courseworkLoading.set(false)),
      )
      .subscribe({
        next: ({ assessments, results }) => {
          const scores = new Map(results.map((result) => [result.assessment.id, result.points]));

          this.examAssessments.set(assessments.filter((assessment) => assessment.type === 'EXAM'));
          this.coursework.set(
            assessments
              .filter((assessment) => assessment.type !== 'EXAM')
              .map((assessment) => {
                const points = scores.get(assessment.id) ?? null;
                return { assessment, saved: points, points };
              }),
          );
        },
        error: () => this.courseworkError.set('Učitavanje obaveza nije uspelo.'),
      });
  }

  private loadAttempts(): void {
    this.scheduling
      .getAssignedExams(this.subjectId())
      .pipe(
        switchMap((sittings) =>
          sittings.length
            ? forkJoin(
                sittings.map((sitting) =>
                  this.grading.getExamRoster(sitting.id).pipe(
                    map((rows): RegisteredAttempt | null => {
                      const row = rows.find((item) => item.studentId === this.studentId());
                      return row ? { examId: sitting.id, startTime: sitting.startTime, row } : null;
                    }),
                  ),
                ),
              )
            : of<RegisteredAttempt[]>([]),
        ),
        map((attempts) =>
          attempts.filter((attempt): attempt is RegisteredAttempt => attempt !== null),
        ),
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.attemptsLoading.set(false)),
      )
      .subscribe({
        next: (attempts) => this.attempts.set(attempts),
        error: () => this.attemptsError.set('Učitavanje prijava za ispite nije uspelo.'),
      });
  }

  editCoursework(assessmentId: number, points: number | null): void {
    this.coursework.update((rows) =>
      rows.map((row) => (row.assessment.id === assessmentId ? { ...row, points } : row)),
    );
  }

  saveCoursework(): void {
    if (this.saving()) return;

    const changes: { studentId: number; assessmentId: number; points: number }[] = [];
    for (const row of this.courseworkChanged()) {
      if (
        row.points === null ||
        !Number.isInteger(row.points) ||
        row.points < 0 ||
        row.points > row.assessment.maxPoints
      ) {
        this.actionError.set('Proverite unete poene.');
        return;
      }

      changes.push({
        studentId: this.studentId(),
        assessmentId: row.assessment.id,
        points: row.points,
      });
    }

    if (!changes.length) return;

    this.beginSave();
    this.grading
      .saveCourseworkBulk(this.subjectId(), changes)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          this.coursework.update((rows) => rows.map((row) => ({ ...row, saved: row.points })));
          this.message.set('Poeni su sačuvani.');
        },
        error: () => this.actionError.set('Čuvanje poena nije uspelo.'),
      });
  }

  selectExam(examId: number | null): void {
    this.selectedExamId.set(examId);
    const row = this.activeAttempt()?.row;
    this.examPoints.set(row?.points ?? null);
    this.examAssessmentId.set(row?.assessmentId ?? this.examAssessments()[0]?.id ?? null);
    this.actionError.set('');
    this.message.set('');
  }

  saveExam(): void {
    const attempt = this.activeAttempt();
    const assessment = this.examAssessment();
    const points = this.examPoints();
    if (!attempt || !assessment || this.saving()) return;

    if (
      points === null ||
      !Number.isInteger(points) ||
      points < 0 ||
      points > assessment.maxPoints
    ) {
      this.actionError.set('Proverite unete ispitne poene.');
      return;
    }

    this.beginSave();
    this.grading
      .saveRegisteredExamPoints(attempt.examId, attempt.row.registrationId, assessment.id, points)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (row) => {
          this.attempts.update((items) =>
            items.map((item) => (item.examId === attempt.examId ? { ...item, row } : item)),
          );
          this.message.set('Ispitni poeni su sačuvani.');
        },
        error: () => this.actionError.set('Čuvanje ispitnih poena nije uspelo.'),
      });
  }

  publishGrade(): void {
    const attemptId = this.activeAttempt()?.row.attemptId;
    if (attemptId == null || !this.canPublish()) return;
    if (!window.confirm('Objaviti ocenu za ovaj ispitni termin?')) return;

    this.beginSave();
    this.grading
      .publishGrade(attemptId, this.subjectId(), this.subjectName())
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (grade) => {
          this.message.set(`Objavljena ocena: ${grade.value}.`);
          this.published.emit();
        },
        error: () => this.actionError.set('Objavljivanje ocene nije uspelo.'),
      });
  }

  assessmentLabel(type: Assessment['type']): string {
    return this.labels[type];
  }

  private beginSave(): void {
    this.saving.set(true);
    this.actionError.set('');
    this.message.set('');
  }
}
