import { Component, computed, inject, OnInit, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TabsModule } from 'primeng/tabs';
import { forkJoin, type Subscription } from 'rxjs';
import { ExamGrading } from '../../components/exam-grading/exam-grading';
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
import { DecimalPipe } from '@angular/common';

interface ScoreDraft {
  studentId: number;
  assessmentId: number;
  value: string;
}

@Component({
  selector: 'app-moji-predmeti',
  imports: [Modal, FormsModule, TabsModule, ExamGrading, DecimalPipe],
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
  drafts = signal<ScoreDraft[]>([]);

  detailsTab = signal<string | number | undefined>('coursework');
  examGrading = viewChild(ExamGrading);

  pointsByStudent = computed(
    () => new Map((this.results() ?? []).map((result) => [result.studentId, result.points])),
  );

  draftByStudent = computed(
    () =>
      new Map(
        this.drafts()
          .filter((draft) => draft.assessmentId === this.activeAssessment()?.id)
          .map((draft) => [draft.studentId, draft.value]),
      ),
  );

  assessmentStats = computed(() => {
    const students = this.students();
    if (students === null || this.results() === null) {
      return null;
    }

    const scores = this.pointsByStudent();
    let graded = 0;
    let totalPoints = 0;

    for (const student of students) {
      const points = scores.get(student.id);
      if (points === undefined) {
        continue;
      }

      graded++;
      totalPoints += points;
    }

    return {
      graded,
      enrolled: students.length,
      average: graded > 0 ? totalPoints / graded : null,
      percentage: students.length > 0 ? (graded / students.length) * 100 : null,
    };
  });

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
    this.drafts.set([]);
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

  selectAssessment(id: string | number | undefined): void {
    const assessment = this.courseworkAssessments().find((item) => item.id === id);
    if (!assessment) {
      return;
    }

    this.pointsRequest?.unsubscribe();
    this.activeAssessment.set(assessment);
    this.results.set(null);
    this.pointsError.set(false);

    this.pointsRequest = this.grading
      .getAssessmentResults(assessment.subjectId, assessment.id)
      .subscribe({
        next: (results) => this.results.set(results),
        error: () => this.pointsError.set(true),
      });
  }

  editPoints(studentId: number, assessmentId: number, value: string): void {
    const saved = this.pointsByStudent().get(studentId);
    const unchanged = value.trim() === '' ? saved === undefined : Number(value) === saved;

    this.pointsSaveError.set('');
    this.drafts.update((drafts) => {
      const others = drafts.filter(
        (draft) => draft.studentId !== studentId || draft.assessmentId !== assessmentId,
      );
      return unchanged ? others : [...others, { studentId, assessmentId, value }];
    });
  }

  saveCoursework(): void {
    const subject = this.selectedSubject();
    const drafts = this.drafts();
    if (!subject || this.pointsSaving() || drafts.length === 0) {
      return;
    }

    const changes = [];
    for (const draft of drafts) {
      const assessment = this.courseworkAssessments().find(
        (item) => item.id === draft.assessmentId,
      );
      const points = Number(draft.value);
      if (
        !assessment ||
        draft.value.trim() === '' ||
        !Number.isInteger(points) ||
        points < 0 ||
        points > assessment.maxPoints
      ) {
        this.pointsSaveError.set('Proverite unete poene u karticama obaveza.');
        return;
      }
      changes.push({ studentId: draft.studentId, assessmentId: draft.assessmentId, points });
    }

    this.pointsSaveError.set('');
    this.pointsSaving.set(true);
    this.grading.saveCourseworkBulk(subject.id, changes).subscribe({
      next: () => {
        this.pointsSaving.set(false);
        if (this.selectedSubject() === subject) {
          this.drafts.set([]);
          this.selectAssessment(this.activeAssessment()?.id);
        }
      },
      error: () => {
        this.pointsSaving.set(false);
        if (this.selectedSubject() === subject) {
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
        if (this.selectedSubject() === subject) {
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
