import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TableModule } from 'primeng/table';
import { concatMap, forkJoin, from } from 'rxjs';
import { type StudentSummary } from '../../services/curriculum';
import { Grading, type Assessment, type ExamAttemptRow } from '../../services/grading';
import { Scheduling, type Exam } from '../../services/scheduling';

@Component({
  selector: 'app-exam-grading',
  imports: [DatePipe, FormsModule, TableModule],
  templateUrl: './exam-grading.html',
  styleUrl: './exam-grading.scss',
})
export class ExamGrading implements OnInit {
  private grading = inject(Grading);
  private scheduling = inject(Scheduling);

  subjectId = input.required<number>();
  students = input.required<StudentSummary[]>();

  studentsById = computed(() => new Map(this.students().map((student) => [student.id, student])));

  sittings = signal<Pick<Exam, 'id' | 'startTime'>[]>([]);
  sittingId = signal<number | null>(null);
  assessments = signal<Assessment[]>([]);
  assessmentId = signal<number | null>(null);
  rows = signal<ExamAttemptRow[]>([]);
  drafts = signal<Record<number, string>>({});
  hasChanges = computed(() => Object.keys(this.drafts()).length > 0);

  loading = signal(true);
  loadingRoster = signal(false);
  saving = signal(false);
  loadError = signal('');
  rosterError = signal('');
  saveError = signal('');

  publishedMessage = signal('');

  canPublish = computed(
    () =>
      this.sittingId() !== null &&
      !this.loadingRoster() &&
      !this.saving() &&
      !this.hasChanges() &&
      this.rows().length > 0 &&
      this.rows().every((row) => row.attemptId !== null && row.points !== null),
  );

  minPoints: number | null = null;
  maxPoints: number | null = null;

  ngOnInit(): void {
    forkJoin({
      sittings: this.scheduling.getAssignedExams(this.subjectId()),
      assessments: this.grading.getAssessments(this.subjectId()),
    }).subscribe({
      next: ({ sittings, assessments }) => {
        const examAssessments = assessments.filter((assessment) => assessment.type === 'EXAM');
        this.sittings.set(sittings);
        this.assessments.set(examAssessments);
        this.assessmentId.set(examAssessments[0]?.id ?? null);
        this.loading.set(false);

        if (sittings[0]) {
          this.loadRoster(sittings[0].id);
        }
      },
      error: () => {
        this.loading.set(false);
        this.loadError.set('Učitavanje ispita nije uspelo.');
      },
    });
  }

  publish(subjectName: string): void {
    const examId = this.sittingId();
    if (examId === null || !this.canPublish()) {
      return;
    }

    if (!window.confirm('Objaviti ocene za ovaj termin?')) {
      return;
    }

    this.saveError.set('');
    this.publishedMessage.set('');
    this.saving.set(true);

    this.grading.publishSitting(examId, subjectName).subscribe({
      next: () => {
        this.publishedMessage.set('Ocene su objavljene.');
        this.saving.set(false);
      },
      error: () => {
        this.saveError.set('Objavljivanje ocena nije uspelo.');
        this.saving.set(false);
      },
    });
  }

  loadRoster(examId: number): void {
    this.sittingId.set(examId);
    this.rows.set([]);
    this.drafts.set({});
    this.rosterError.set('');
    this.saveError.set('');
    this.loadingRoster.set(true);

    this.grading.getExamRoster(examId).subscribe({
      next: (rows) => {
        this.rows.set(rows);
        this.loadingRoster.set(false);
      },
      error: () => {
        this.rosterError.set('Učitavanje prijavljenih studenata nije uspelo.');
        this.loadingRoster.set(false);
      },
    });
  }

  createAssessment(): void {
    const min = this.minPoints;
    const max = this.maxPoints;
    if (this.saving()) {
      return;
    }

    if (
      min === null ||
      max === null ||
      !Number.isInteger(min) ||
      !Number.isInteger(max) ||
      min < 0 ||
      max < 1 ||
      min > max
    ) {
      this.saveError.set('Unesite ispravan minimalni i maksimalni broj poena.');
      return;
    }

    this.saveError.set('');
    this.saving.set(true);
    this.grading.createExamAssessment(this.subjectId(), min, max).subscribe({
      next: (assessment) => {
        this.assessments.update((items) => [...items, assessment]);
        this.assessmentId.set(assessment.id);
        this.saving.set(false);
      },
      error: () => {
        this.saveError.set('Čuvanje ispitne obaveze nije uspelo.');
        this.saving.set(false);
      },
    });
  }

  assessmentFor(row: ExamAttemptRow): Assessment | undefined {
    const id = row.assessmentId ?? this.assessmentId();
    return this.assessments().find((assessment) => assessment.id === id);
  }

  editPoints(row: ExamAttemptRow, value: string): void {
    const unchanged = value.trim() === '' ? row.points === null : Number(value) === row.points;

    this.saveError.set('');
    this.drafts.update((drafts) => {
      const updated = { ...drafts };
      if (unchanged) {
        delete updated[row.registrationId];
      } else {
        updated[row.registrationId] = value;
      }
      return updated;
    });
  }

  savePoints(): void {
    const examId = this.sittingId();
    if (examId === null || this.saving() || !this.hasChanges()) {
      return;
    }

    const drafts = this.drafts();
    const changes: { registrationId: number; assessmentId: number; points: number }[] = [];

    for (const row of this.rows()) {
      const value = drafts[row.registrationId];
      if (value === undefined) {
        continue;
      }

      const assessment = this.assessmentFor(row);
      const points = Number(value);
      if (
        !assessment ||
        value.trim() === '' ||
        !Number.isInteger(points) ||
        points < 0 ||
        points > assessment.maxPoints
      ) {
        const student = this.studentsById().get(row.studentId);
        this.saveError.set(
          `Proverite unete poene za ${student?.index ?? 'studenta #' + row.studentId}.`,
        );
        return;
      }

      changes.push({ registrationId: row.registrationId, assessmentId: assessment.id, points });
    }

    this.saveError.set('');
    this.saving.set(true);

    from(changes)
      .pipe(
        concatMap((change) =>
          this.grading.saveRegisteredExamPoints(
            examId,
            change.registrationId,
            change.assessmentId,
            change.points,
          ),
        ),
      )
      .subscribe({
        next: (saved) => {
          this.rows.update((rows) =>
            rows.map((row) => (row.registrationId === saved.registrationId ? saved : row)),
          );
          this.drafts.update((drafts) => {
            const updated = { ...drafts };
            delete updated[saved.registrationId];
            return updated;
          });
        },
        error: () => {
          this.saveError.set('Čuvanje je prekinuto. Neuspešno sačuvane izmene ostale su u tabeli.');
          this.saving.set(false);
        },
        complete: () => this.saving.set(false),
      });
  }
}
