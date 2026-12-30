import { DatePipe, formatDate } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import { TableModule } from 'primeng/table';
import { TabsModule } from 'primeng/tabs';
import { forkJoin } from 'rxjs';
import { AdminProfileEditor } from '../../components/admin-profile-editor/admin-profile-editor';
import { StudentSearch } from '../../components/student-search/student-search';
import { keycloak } from '../../keycloak';
import { Curriculum, type AdvancementStatus } from '../../services/curriculum';
import { Grading, type PublishedGrade } from '../../services/grading';
import type { StudentDetails } from '../../services/student';
import type { UserProfile } from '../../services/user';
import { Dokumenta } from '../dokumenta/dokumenta';
import { Finansije } from '../finansije/finansije';
import { PrijavaIspita } from '../prijava-ispita/prijava-ispita';
import { PrijavljeniIspiti } from '../prijavljeni-ispiti/prijavljeni-ispiti';
import { ButtonModule } from 'primeng/button';
import { AdminSubjectGrading } from '../../components/admin-subject-grading/admin-subject-grading';

interface SubjectResult {
  name: string;
  studyYear: number | null;
  ects: number | null;
  grade: PublishedGrade | null;
}

interface SubjectResult {
  subjectId: number;
  name: string;
  studyYear: number | null;
  ects: number | null;
  grade: PublishedGrade | null;
}

@Component({
  selector: 'app-studenti',
  imports: [
    StudentSearch,
    TabsModule,
    Dokumenta,
    AdminProfileEditor,
    Finansije,
    PrijavaIspita,
    PrijavljeniIspiti,
    TableModule,
    DatePipe,
    ButtonModule,
    AdminSubjectGrading,
  ],
  templateUrl: './studenti.html',
  styleUrl: './studenti.scss',
})
export class Studenti {
  private grading = inject(Grading);
  private curriculum = inject(Curriculum);
  private gradesReload = signal(0);

  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');
  selectedStudent = signal<StudentDetails | null>(null);
  profileTab = signal<string | number | undefined>('profil');
  examTab = signal<string | number | undefined>('prijava');

  subjectResults = signal<SubjectResult[]>([]);
  gradesLoading = signal(false);
  gradesError = signal(false);

  advancement = signal<AdvancementStatus | null>(null);
  advancementError = signal('');
  advancing = signal(false);
  advanceError = signal('');
  advanceMessage = signal('');

  studyProgramName = signal('');
  gradingSubject = signal<SubjectResult | null>(null);

  constructor() {
    effect((onCleanup) => {
      const student = this.selectedStudent();
      this.studyProgramName.set('');

      if (!student) {
        return;
      }

      const today = formatDate(new Date(), 'yyyy-MM-dd', 'en-US');
      const request = this.curriculum.getStudentEnrollments(student.id).subscribe({
        next: (enrollments) => {
          const current = enrollments
            .filter(
              (enrollment) =>
                enrollment.startDate <= today &&
                (enrollment.endDate === null || enrollment.endDate >= today),
            )
            .sort((a, b) => b.startDate.localeCompare(a.startDate) || b.id - a.id)[0];

          this.studyProgramName.set(current?.studyProgram.name ?? '');
        },
        error: () => this.studyProgramName.set(''),
      });

      onCleanup(() => request.unsubscribe());
    });

    effect((onCleanup) => {
      const student = this.selectedStudent();
      if (this.profileTab() !== 'ocene' || !student) {
        return;
      }

      this.gradesReload();
      this.subjectResults.set([]);
      this.gradesLoading.set(true);
      this.gradesError.set(false);
      this.advancement.set(null);
      this.advancementError.set('');

      const resultsRequest = forkJoin({
        grades: this.grading.getStudentPublishedGrades(student.id),
        unpassed: this.curriculum.getStudentUnpassedSubjects(student.id),
        programSubjects: this.curriculum.getStudentProgramSubjects(student.id),
      }).subscribe({
        next: ({ grades, unpassed, programSubjects }) => {
          const gradesBySubject = new Map(grades.map((grade) => [grade.subjectId, grade]));
          const subjectsById = new Map(
            [...programSubjects, ...unpassed].map((subject) => [subject.id, subject]),
          );
          const subjectIds = new Set([
            ...unpassed.map((subject) => subject.id),
            ...grades.map((grade) => grade.subjectId),
          ]);

          const results = [...subjectIds].map((id): SubjectResult => {
            const subject = subjectsById.get(id);
            const grade = gradesBySubject.get(id) ?? null;

            return {
              subjectId: id,
              name: subject?.name ?? grade?.subjectName ?? `Predmet #${id}`,
              studyYear: subject?.studyYear ?? null,
              ects: subject?.ects ?? null,
              grade,
            };
          });

          results.sort(
            (a, b) =>
              (a.studyYear ?? Number.MAX_SAFE_INTEGER) - (b.studyYear ?? Number.MAX_SAFE_INTEGER) ||
              a.name.localeCompare(b.name, 'sr-Latn', { numeric: true }),
          );

          this.subjectResults.set(results);
          this.gradesLoading.set(false);
        },
        error: () => {
          this.gradesError.set(true);
          this.gradesLoading.set(false);
        },
      });

      const statusRequest = this.curriculum.getAdvancementStatus(student.id).subscribe({
        next: (status) => this.advancement.set(status),
        error: (response) => {
          this.advancementError.set(
            response.status === 404
              ? 'Student nema aktivan upis.'
              : 'Učitavanje uslova za upis nije uspelo.',
          );
        },
      });

      onCleanup(() => {
        resultsRequest.unsubscribe();
        statusRequest.unsubscribe();
      });
    });
  }

  selectStudent(student: StudentDetails | null): void {
    this.profileTab.set('profil');
    this.examTab.set('prijava');
    this.advanceError.set('');
    this.advanceMessage.set('');
    this.selectedStudent.set(student);
  }

  reloadGrades(): void {
    this.gradesReload.update((revision) => revision + 1);
  }

  advanceStudent(studentId: number): void {
    const status = this.advancement();
    if (!status || status.blockedReason || this.advancing()) {
      return;
    }

    const targetYear = status.currentYear + 1;
    if (!window.confirm(`Upisati studenta u ${targetYear}. godinu?`)) {
      return;
    }

    this.advancing.set(true);
    this.advanceError.set('');
    this.advanceMessage.set('');

    this.curriculum.advanceStudent(studentId, targetYear).subscribe({
      next: () => {
        this.advancing.set(false);
        if (this.selectedStudent()?.id === studentId) {
          this.advancement.set(null);
          this.advanceMessage.set(`Student je upisan u ${targetYear}. godinu.`);
          this.gradesReload.update((revision) => revision + 1);
        }
      },
      error: (response) => {
        this.advancing.set(false);
        if (this.selectedStudent()?.id === studentId) {
          this.advanceError.set(
            response.status === 409
              ? 'Upis nije izvršen. Proverite trenutne uslove za upis.'
              : 'Upis naredne godine nije uspeo.',
          );
          this.gradesReload.update((revision) => revision + 1);
        }
      },
    });
  }

  applyProfile(profile: UserProfile, studentId: number, search: StudentSearch): void {
    const updated = profile.students.find((student) => student.id === studentId);
    if (updated) {
      this.selectedStudent.set(updated);
      search.results.update((results) =>
        results.map((student) => (student.id === updated.id ? updated : student)),
      );
    }
  }
}
