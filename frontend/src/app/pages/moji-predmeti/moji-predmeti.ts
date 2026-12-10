import { Component, inject, OnInit, signal, computed } from '@angular/core';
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
  type StudentAssessment,
  CourseworkType,
} from '../../services/grading';
import { FormsModule } from '@angular/forms';
import { TabsModule } from 'primeng/tabs';

@Component({
  selector: 'app-moji-predmeti',
  imports: [Modal, FormsModule, TabsModule],
  templateUrl: './moji-predmeti.html',
  styleUrl: './moji-predmeti.scss',
})
export class MojiPredmeti implements OnInit {
  private curriculum = inject(Curriculum);
  private rosterRequest?: Subscription;

  private grading = inject(Grading);
  private assessmentRequest?: Subscription;

  isStaff = keycloak.hasRealmRole('STAFF');
  assignments = signal<TeachingAssignment[] | null>(null);
  error = signal(false);

  selectedSubject = signal<Subject | null>(null);
  students = signal<StudentSummary[] | null>(null);
  rosterError = signal(false);

  courseworkAssessments = signal<Assessment[]>([]);
  activeAssessment = signal<Assessment | null>(null);
  tabResults = signal<StudentAssessment[] | null>(null);
  tabPointsByStudent = computed(
    () =>
      new Map<number, number>(
        (this.tabResults() ?? []).map((result) => [result.studentId, result.points]),
      ),
  );
  tabError = signal(false);

  courseworkTypes: CourseworkType[] = ['TEST', 'PROJECT', 'PRESENTATION', 'PAPER'];

  courseworkForm: { type: CourseworkType; maxPoints: number | null } = {
    type: 'TEST',
    maxPoints: null,
  };

  courseworkFormVisible = signal(false);
  courseworkFormError = signal('');
  courseworkSaving = signal(false);

  private tabResultsRequest?: Subscription;

  assessmentTitle = signal('');
  assessmentVisible = signal(false);

  assessmentDetails = signal<{
    assessments: Assessment[];
    results: StudentAssessment[];
  } | null>(null);

  assessmentError = signal(false);

  private assessmentContext: { studentId: number; subjectId: number } | null = null;

  publishedGrade = signal<number | null>(null);

  assessmentSaving = signal(false);
  assessmentSaveError = signal('');

  roleLabels = {
    PROF: 'Profesor',
    TA: 'Asistent',
    DEMO: 'Demonstrator',
  };

  assessmentLabels = {
    PROJECT: 'Projekat',
    PRESENTATION: 'Prezentacija',
    PAPER: 'Rad',
    TEST: 'Kolokvijum',
    EXAM: 'Ispit',
  };

  resultsFor(assessmentId: number): StudentAssessment[] {
    return (
      this.assessmentDetails()?.results.filter((result) => result.assessment.id === assessmentId) ??
      []
    );
  }

  ngOnInit(): void {
    if (this.isStaff) {
      this.curriculum.getMyTeachingAssignments().subscribe({
        next: (assignments) => this.assignments.set(assignments),
        error: () => this.error.set(true),
      });
    }
  }

  openRoster(subject: Subject): void {
    this.rosterRequest?.unsubscribe();
    this.tabResultsRequest?.unsubscribe();

    this.selectedSubject.set(subject);
    this.students.set(null);
    this.rosterError.set(false);
    this.courseworkAssessments.set([]);
    this.activeAssessment.set(null);
    this.tabResults.set(null);
    this.tabError.set(false);

    this.rosterRequest = forkJoin({
      students: this.curriculum.getStudentsForSubject(subject.id),
      assessments: this.grading.getAssessments(subject.id),
    }).subscribe({
      next: ({ students, assessments }) => {
        const coursework = assessments.filter((assessment) => assessment.type !== 'EXAM');

        this.students.set(students);
        this.courseworkAssessments.set(coursework);

        if (coursework[0]) {
          this.selectAssessment(coursework[0]);
        }
      },
      error: () => this.rosterError.set(true),
    });
  }

  selectAssessment(assessment: Assessment): void {
    this.tabResultsRequest?.unsubscribe();
    this.activeAssessment.set(assessment);
    this.tabResults.set(null);
    this.tabError.set(false);

    this.tabResultsRequest = this.grading
      .getAssessmentResults(assessment.subjectId, assessment.id)
      .subscribe({
        next: (results) => this.tabResults.set(results),
        error: () => this.tabError.set(true),
      });
  }

  onAssessmentTabChange(value: string | number | undefined): void {
    const assessment = this.courseworkAssessments().find((item) => item.id === value);

    if (assessment) {
      this.selectAssessment(assessment);
    }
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
        this.courseworkAssessments.update((items) => [...items, assessment]);
        this.courseworkFormVisible.set(false);
        this.selectAssessment(assessment);
      },
      error: () => {
        this.courseworkSaving.set(false);
        this.courseworkFormError.set('Kreiranje obaveze nije uspelo.');
      },
    });
  }

  openAssessments(student: StudentSummary): void {
    const subject = this.selectedSubject();
    if (!subject) {
      return;
    }

    this.assessmentRequest?.unsubscribe();
    this.assessmentContext = { studentId: student.id, subjectId: subject.id };
    this.assessmentSaveError.set('');
    this.assessmentDetails.set(null);
    this.assessmentError.set(false);
    this.assessmentTitle.set(`${student.lastName} ${student.firstName}`);
    this.assessmentVisible.set(true);

    this.assessmentRequest = this.grading.getStudentAssessments(student.id, subject.id).subscribe({
      next: (results) =>
        this.assessmentDetails.set({
          assessments: this.courseworkAssessments(),
          results: results.filter((result) => result.assessment.type !== 'EXAM'),
        }),
      error: () => this.assessmentError.set(true),
    });
  }

  saveCourseworkPoints(assessment: Assessment, input: string): void {
    const context = this.assessmentContext;
    if (!context || this.assessmentSaving()) {
      return;
    }

    const points = this.readPoints(input, assessment.maxPoints);
    if (points === null) {
      return;
    }

    this.assessmentSaveError.set('');
    this.assessmentSaving.set(true);

    this.grading
      .saveCourseworkPoints(context.studentId, context.subjectId, assessment.id, points)
      .subscribe({
        next: (saved) => {
          this.assessmentSaving.set(false);
          if (this.assessmentContext !== context) {
            return;
          }

          this.assessmentDetails.update((details) => {
            if (!details) {
              return details;
            }

            return {
              ...details,
              results: [
                ...details.results.filter((result) => result.assessment.id !== assessment.id),
                saved,
              ],
            };
          });

          const active = this.activeAssessment();
          if (active?.id === assessment.id) {
            this.selectAssessment(active);
          }
        },
        error: () => {
          this.assessmentSaving.set(false);
          if (this.assessmentContext === context) {
            this.assessmentSaveError.set('Čuvanje poena nije uspelo.');
          }
        },
      });
  }

  private readPoints(input: string, maxPoints: number): number | null {
    const points = Number(input);

    if (input.trim() === '' || !Number.isInteger(points) || points < 0 || points > maxPoints) {
      this.assessmentSaveError.set(`Unesite ceo broj poena od 0 do ${maxPoints}.`);
      return null;
    }

    return points;
  }
}
