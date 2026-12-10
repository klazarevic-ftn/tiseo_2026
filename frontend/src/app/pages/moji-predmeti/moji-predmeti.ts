import { Component, inject, OnInit, signal } from '@angular/core';
import { forkJoin, type Subscription } from 'rxjs';
import { Modal } from '../../components/modal/modal';
import { keycloak } from '../../keycloak';
import {
  Curriculum,
  type StudentSummary,
  type Subject,
  type TeachingAssignment,
} from '../../services/curriculum';
import { Grading, type Assessment, type StudentAssessment } from '../../services/grading';

@Component({
  selector: 'app-moji-predmeti',
  imports: [Modal],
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

  assessmentTitle = signal('');
  assessmentVisible = signal(false);

  assessmentDetails = signal<{
    assessments: Assessment[];
    results: StudentAssessment[];
  } | null>(null);

  assessmentError = signal(false);

  private assessmentContext: {
    studentId: number;
    subjectId: number;
    subjectName: string;
  } | null = null;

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
    this.selectedSubject.set(subject);
    this.students.set(null);
    this.rosterError.set(false);

    this.rosterRequest = this.curriculum.getStudentsForSubject(subject.id).subscribe({
      next: (students) => this.students.set(students),
      error: () => this.rosterError.set(true),
    });
  }

  openAssessments(student: StudentSummary): void {
    const subject = this.selectedSubject();
    if (!subject) {
      return;
    }

    this.assessmentRequest?.unsubscribe();
    this.assessmentContext = {
      studentId: student.id,
      subjectId: subject.id,
      subjectName: subject.name,
    };
    this.publishedGrade.set(null);
    this.assessmentSaveError.set('');
    this.assessmentDetails.set(null);
    this.assessmentError.set(false);
    this.assessmentTitle.set(`${student.lastName} ${student.firstName}`);
    this.assessmentVisible.set(true);

    this.assessmentRequest = forkJoin({
      assessments: this.grading.getAssessments(subject.id),
      results: this.grading.getStudentAssessments(student.id, subject.id),
    }).subscribe({
      next: (details) => this.assessmentDetails.set(details),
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

  saveExamPoints(attempt: StudentAssessment, input: string): void {
    const context = this.assessmentContext;
    if (!context || this.assessmentSaving()) {
      return;
    }

    const points = this.readPoints(input, attempt.assessment.maxPoints);
    if (points === null) {
      return;
    }

    this.assessmentSaveError.set('');
    this.assessmentSaving.set(true);

    this.grading.saveExamPoints(attempt.id, context.subjectId, points).subscribe({
      next: () => {
        this.assessmentSaving.set(false);
        if (this.assessmentContext !== context) {
          return;
        }

        this.assessmentDetails.update(
          (details) =>
            details && {
              ...details,
              results: details.results.map((result) =>
                result.id === attempt.id ? { ...result, points, graded: true } : result,
              ),
            },
        );
      },
      error: () => {
        this.assessmentSaving.set(false);
        if (this.assessmentContext === context) {
          this.assessmentSaveError.set('Čuvanje poena sa ispita nije uspelo.');
        }
      },
    });
  }

  publishExamGrade(attempt: StudentAssessment): void {
    const context = this.assessmentContext;
    if (!context || this.assessmentSaving()) {
      return;
    }

    this.assessmentSaveError.set('');
    this.assessmentSaving.set(true);

    this.grading.publishGrade(attempt.id, context.subjectId, context.subjectName).subscribe({
      next: (grade) => {
        this.assessmentSaving.set(false);
        if (this.assessmentContext === context) {
          this.publishedGrade.set(grade.value);
        }
      },
      error: () => {
        this.assessmentSaving.set(false);
        if (this.assessmentContext === context) {
          this.assessmentSaveError.set('Objavljivanje ocene nije uspelo.');
        }
      },
    });
  }
}
