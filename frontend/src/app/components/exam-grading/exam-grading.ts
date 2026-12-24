import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TableModule } from 'primeng/table';
import { forkJoin } from 'rxjs';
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

  loading = signal(true);
  loadingRoster = signal(false);
  saving = signal(false);
  loadError = signal('');
  rosterError = signal('');
  saveError = signal('');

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

  loadRoster(examId: number): void {
    this.sittingId.set(examId);
    this.rows.set([]);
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

  savePoints(row: ExamAttemptRow, value: string): void {
    const examId = this.sittingId();
    const assessment = this.assessmentFor(row);
    if (examId === null || !assessment || this.saving()) {
      return;
    }

    const points = Number(value);
    if (
      value.trim() === '' ||
      !Number.isInteger(points) ||
      points < 0 ||
      points > assessment.maxPoints
    ) {
      this.saveError.set(`Unesite ceo broj poena od 0 do ${assessment.maxPoints}.`);
      return;
    }

    this.saveError.set('');
    this.saving.set(true);
    this.grading
      .saveRegisteredExamPoints(examId, row.registrationId, assessment.id, points)
      .subscribe({
        next: (saved) => {
          this.rows.update((rows) =>
            rows.map((item) => (item.registrationId === saved.registrationId ? saved : item)),
          );
          this.saving.set(false);
        },
        error: () => {
          this.saveError.set('Čuvanje poena nije uspelo.');
          this.saving.set(false);
        },
      });
  }
}
