import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin, type Subscription } from 'rxjs';
import { Modal } from '../../components/modal/modal';
import { keycloak } from '../../keycloak';
import {
  Curriculum,
  type StudentSummary,
  type Subject,
  type TeachingAssignment,
} from '../../services/curriculum';
import {
  Grading,
  type Assessment,
  type CourseworkType,
  type StudentAssessment,
} from '../../services/grading';

@Component({
  selector: 'app-moji-predmeti',
  imports: [Modal, FormsModule],
  templateUrl: './moji-predmeti.html',
  styleUrl: './moji-predmeti.scss',
})
export class MojiPredmeti implements OnInit {
  private curriculum = inject(Curriculum);
  private grading = inject(Grading);
  private rosterRequest?: Subscription;
  private pointsRequest?: Subscription;

  isStaff = keycloak.hasRealmRole('STAFF');
  assignments = signal<TeachingAssignment[] | null>(null);
  error = signal(false);

  selectedSubject = signal<Subject | null>(null);
  students = signal<StudentSummary[] | null>(null);
  rosterError = signal(false);

  courseworkAssessments = signal<Assessment[]>([]);
  activeAssessment = signal<Assessment | null>(null);
  results = signal<StudentAssessment[] | null>(null);
  pointsByStudent = computed(
    () => new Map((this.results() ?? []).map((result) => [result.studentId, result.points])),
  );
  pointsError = signal(false);
  pointsSaving = signal(false);
  pointsSaveError = signal('');

  courseworkTypes: CourseworkType[] = ['TEST', 'PROJECT', 'PRESENTATION', 'PAPER'];
  courseworkForm: { type: CourseworkType; maxPoints: number | null } = {
    type: 'TEST',
    maxPoints: null,
  };
  courseworkFormVisible = signal(false);
  courseworkFormError = signal('');
  courseworkSaving = signal(false);

  roleLabels = { PROF: 'Profesor', TA: 'Asistent', DEMO: 'Demonstrator' };
  assessmentLabels = {
    PROJECT: 'Projekat',
    PRESENTATION: 'Prezentacija',
    PAPER: 'Rad',
    TEST: 'Kolokvijum',
    EXAM: 'Ispit',
  };

  ngOnInit(): void {
    if (this.isStaff) {
      this.curriculum.getMyTeachingAssignments().subscribe({
        next: (assignments) => this.assignments.set(assignments),
        error: () => this.error.set(true),
      });
    }
  }

  openDetails(subject: Subject): void {
    this.rosterRequest?.unsubscribe();
    this.pointsRequest?.unsubscribe();
    this.selectedSubject.set(subject);
    this.students.set(null);
    this.rosterError.set(false);
    this.courseworkAssessments.set([]);
    this.activeAssessment.set(null);
    this.results.set(null);
    this.pointsSaveError.set('');

    this.rosterRequest = forkJoin({
      students: this.curriculum.getStudentsForSubject(subject.id),
      assessments: this.grading.getAssessments(subject.id),
    }).subscribe({
      next: ({ students, assessments }) => {
        const coursework = assessments.filter((assessment) => assessment.type !== 'EXAM');
        this.students.set(students);
        this.courseworkAssessments.set(coursework);

        if (coursework[0]) {
          this.selectAssessment(coursework[0].id);
        }
      },
      error: () => this.rosterError.set(true),
    });
  }

  closeDetails(): void {
    this.rosterRequest?.unsubscribe();
    this.pointsRequest?.unsubscribe();
    this.courseworkFormVisible.set(false);
    this.selectedSubject.set(null);
  }

  selectAssessment(id: number): void {
    const assessment = this.courseworkAssessments().find((item) => item.id === id);
    if (!assessment) {
      return;
    }

    this.pointsRequest?.unsubscribe();
    this.activeAssessment.set(assessment);
    this.results.set(null);
    this.pointsError.set(false);
    this.pointsSaveError.set('');

    this.pointsRequest = this.grading.getAssessmentResults(assessment.subjectId, id).subscribe({
      next: (results) => this.results.set(results),
      error: () => this.pointsError.set(true),
    });
  }

  savePoints(studentId: number, input: string): void {
    const assessment = this.activeAssessment();
    if (!assessment || this.pointsSaving()) {
      return;
    }

    const points = Number(input);
    if (
      input.trim() === '' ||
      !Number.isInteger(points) ||
      points < 0 ||
      points > assessment.maxPoints
    ) {
      this.pointsSaveError.set(`Unesite ceo broj poena od 0 do ${assessment.maxPoints}.`);
      return;
    }

    this.pointsSaveError.set('');
    this.pointsSaving.set(true);

    this.grading
      .saveCourseworkPoints(studentId, assessment.subjectId, assessment.id, points)
      .subscribe({
        next: (saved) => {
          this.pointsSaving.set(false);
          if (
            this.selectedSubject()?.id === assessment.subjectId &&
            this.activeAssessment()?.id === assessment.id
          ) {
            this.results.update((results) => [
              ...(results ?? []).filter((result) => result.studentId !== studentId),
              saved,
            ]);
          }
        },
        error: () => {
          this.pointsSaving.set(false);
          if (
            this.selectedSubject()?.id === assessment.subjectId &&
            this.activeAssessment()?.id === assessment.id
          ) {
            this.pointsSaveError.set('Čuvanje poena nije uspelo.');
          }
        },
      });
  }

  openCourseworkForm(): void {
    this.courseworkForm = { type: 'TEST', maxPoints: null };
    this.courseworkFormError.set('');
    this.courseworkFormVisible.set(true);
  }

  createCourseworkAssessment(): void {
    const subject = this.selectedSubject();
    const { type, maxPoints } = this.courseworkForm;
    if (!subject || this.courseworkSaving()) {
      return;
    }

    if (maxPoints === null || !Number.isInteger(maxPoints) || maxPoints < 1) {
      this.courseworkFormError.set('Unesite pozitivan ceo broj poena.');
      return;
    }

    this.courseworkFormError.set('');
    this.courseworkSaving.set(true);

    this.grading.createCourseworkAssessment(subject.id, type, maxPoints).subscribe({
      next: (assessment) => {
        this.courseworkSaving.set(false);
        if (this.selectedSubject()?.id === subject.id) {
          this.courseworkAssessments.update((items) => [...items, assessment]);
          this.courseworkFormVisible.set(false);
          this.selectAssessment(assessment.id);
        }
      },
      error: () => {
        this.courseworkSaving.set(false);
        this.courseworkFormError.set('Kreiranje obaveze nije uspelo.');
      },
    });
  }
}
