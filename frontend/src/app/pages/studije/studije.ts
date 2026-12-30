import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { forkJoin, of, type Subscription } from 'rxjs';
import studyProgramOptions from './study-program-options.json';
import { Modal } from '../../components/modal/modal';
import { keycloak } from '../../keycloak';
import {
  Curriculum,
  type StudyProgram,
  type StudyProgramRequest,
  type Subject,
  type SubjectRequest,
  TeachingAssignment,
} from '../../services/curriculum';
import { User, type TeachingStaff } from '../../services/user';
import { TableModule } from 'primeng/table';
import { TabsModule } from 'primeng/tabs';

@Component({
  selector: 'app-studije',
  imports: [FormsModule, ButtonModule, Modal, TableModule, TabsModule],
  templateUrl: './studije.html',
  styleUrl: './studije.scss',
})
export class Studije implements OnInit, OnDestroy {
  private curriculum = inject(Curriculum);
  private subjectRequest?: Subscription;

  private user = inject(User);
  private assignmentRequest?: Subscription;

  assignmentLoading = signal(false);
  assignmentLoadFailed = signal(false);
  firstAssignmentPending = signal(false);
  assignmentError = signal('');
  assignments = signal<TeachingAssignment[]>([]);
  teachers = signal<TeachingStaff[]>([]);

  selectedTeacherId: number | null = null;
  assignmentRole: 'PROF' | 'TA' = 'PROF';
  roleLabels = { PROF: 'Glavni profesor', TA: 'Asistent', DEMO: 'Demonstrator' };
  supportingRole: 'TA' | 'DEMO' = 'TA';

  leadProfessor = computed(
    () => this.assignments().find((assignment) => assignment.role === 'PROF') ?? null,
  );

  availableTeachers = computed(() => {
    const assignedIds = new Set(this.assignments().map((assignment) => assignment.teachingStaffId));
    return this.teachers().filter(
      (teacher) => !teacher.user.deleted && !assignedIds.has(teacher.id),
    );
  });

  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');
  programs = signal<StudyProgram[]>([]);
  subjects = signal<Subject[]>([]);
  selectedYear = signal<string | number | undefined>(1);

  subjectsByYear = computed(() => {
    const program = this.selectedProgram();
    const subjects = this.subjects();

    if (!program) {
      return [];
    }

    const lastYear = Math.max(
      Math.ceil(program.noOfSemesters / 2),
      ...subjects.map((subject) => subject.studyYear),
    );

    return Array.from({ length: lastYear }, (_, index) => {
      const year = index + 1;
      const yearSubjects = subjects.filter((subject) => subject.studyYear === year);

      return {
        year,
        semesters: [
          {
            label: 'Zimski semestar',
            subjects: yearSubjects.filter((subject) => subject.semester === 'WINTER'),
          },
          {
            label: 'Letnji semestar',
            subjects: yearSubjects.filter((subject) => subject.semester === 'SUMMER'),
          },
        ],
      };
    });
  });

  selectedProgram = signal<StudyProgram | null>(null);
  pageError = signal('');

  visible = signal(false);
  saving = signal(false);
  formError = signal('');
  form = signal<'program' | 'subject'>('program');
  editingId: number | null = null;
  programDraft: StudyProgramRequest = this.emptyProgram();
  programOptions = studyProgramOptions;
  programTypes = Object.keys(studyProgramOptions) as StudyProgramRequest['type'][];
  subjectProgramName = '';
  subjectDraft: SubjectRequest = this.emptySubject(0);

  ngOnInit(): void {
    if (this.isAdmin) {
      this.loadPrograms();
    }
  }

  ngOnDestroy(): void {
    this.subjectRequest?.unsubscribe();
    this.assignmentRequest?.unsubscribe();
  }

  private loadPrograms(selectedId?: number): void {
    this.pageError.set('');

    this.curriculum.getPrograms().subscribe({
      next: (programs) => {
        this.programs.set(programs);
        const selected = programs.find((program) => program.id === selectedId) ?? programs[0];
        if (selected) {
          this.selectProgram(selected);
        }
      },
      error: () => this.pageError.set('Učitavanje studijskih programa nije uspelo.'),
    });
  }

  selectProgram(program: StudyProgram): void {
    this.subjectRequest?.unsubscribe();

    if (this.selectedProgram()?.id !== program.id) {
      this.selectedYear.set(1);
    }

    this.selectedProgram.set(program);
    this.subjects.set([]);
    this.pageError.set('');

    this.subjectRequest = this.curriculum.getSubjects(program.id).subscribe({
      next: (subjects) => this.subjects.set(subjects),
      error: () => this.pageError.set('Učitavanje predmeta nije uspelo.'),
    });
  }

  openProgram(program?: StudyProgram): void {
    this.editingId = program?.id ?? null;

    if (this.saving()) return;

    if (program) {
      const { id, ...request } = program;
      this.programDraft = request;
    } else {
      this.programDraft = this.emptyProgram();
    }

    this.openForm('program');
  }

  openSubject(subject?: Subject): void {
    const program = this.selectedProgram();
    if (!program || this.saving()) {
      return;
    }
    this.subjectProgramName = program.name;
    this.editingId = subject?.id ?? null;

    if (subject) {
      const { id, studyProgram, ...request } = subject;
      this.subjectDraft = { ...request, studyProgramId: studyProgram.id };
    } else {
      this.subjectDraft = this.emptySubject(program.id);
    }

    this.openForm('subject');
    this.firstAssignmentPending.set(false);
    this.loadSubjectStaff(subject?.id);
  }

  selectProgramType(type: StudyProgramRequest['type']): void {
    this.programDraft.type = type;
    this.programDraft.noOfSemesters = this.durations()[0].semesters;
  }

  durations() {
    return this.programOptions[this.programDraft.type].durations;
  }

  selectedDuration() {
    return this.durations().find((option) => option.semesters === this.programDraft.noOfSemesters);
  }

  saveProgram(): void {
    const duration = this.selectedDuration();
    if (this.saving() || !duration) {
      return;
    }

    this.saving.set(true);
    this.formError.set('');

    const request = { ...this.programDraft, totalECTS: duration.ects };
    this.curriculum.saveProgram(request, this.editingId).subscribe({
      next: (program) => this.finishSave(program.id),
      error: () => this.saveFailed(),
    });
  }

  saveSubject(): void {
    const teacherId = this.selectedTeacherId;
    const needsTeacher = this.leadProfessor() === null;

    if (
      this.saving() ||
      this.assignmentLoading() ||
      this.assignmentLoadFailed() ||
      (needsTeacher && teacherId === null)
    ) {
      return;
    }

    this.saving.set(true);
    this.formError.set('');
    this.assignmentError.set('');

    if (this.firstAssignmentPending() && this.editingId !== null && teacherId !== null) {
      this.addAssignment(this.editingId, teacherId, true);
      return;
    }

    this.curriculum.saveSubject(this.subjectDraft, this.editingId).subscribe({
      next: (subject) => {
        if (!needsTeacher || teacherId === null) {
          this.finishSave(subject.studyProgram.id);
          return;
        }

        this.editingId = subject.id;
        this.firstAssignmentPending.set(true);

        // Keep the saved subject visible so the assignment can also be retried after reopening.
        this.subjects.update((items) => [
          ...items.filter((item) => item.id !== subject.id),
          subject,
        ]);

        this.addAssignment(subject.id, teacherId, true);
      },
      error: () => this.saveFailed(),
    });
  }

  private loadSubjectStaff(subjectId?: number): void {
    this.assignmentRequest?.unsubscribe();
    this.assignmentError.set('');
    this.assignmentLoadFailed.set(false);
    this.assignments.set([]);
    this.teachers.set([]);
    this.selectedTeacherId = null;
    this.assignmentRole = 'PROF';
    this.assignmentLoading.set(true);

    this.assignmentRequest = forkJoin({
      teachers: this.user.getTeachingStaff(),
      assignments:
        subjectId === undefined
          ? of<TeachingAssignment[]>([])
          : this.curriculum.getTeachingAssignments(subjectId),
    }).subscribe({
      next: ({ teachers, assignments }) => {
        this.teachers.set(teachers);
        this.assignments.set(assignments);
        this.assignmentLoading.set(false);
      },
      error: () => {
        this.assignmentLoading.set(false);
        this.assignmentLoadFailed.set(true);
        this.assignmentError.set('Učitavanje nastavnika i angažovanja nije uspelo.');
      },
    });
  }

  teacherName(id: number): string {
    const teacher = this.teachers().find((item) => item.id === id);
    return teacher ? `${teacher.user.firstName} ${teacher.user.lastName}` : `Nastavnik #${id}`;
  }

  saveAssignment(): void {
    const subjectId = this.editingId;
    const teacherId = this.selectedTeacherId;

    if (
      subjectId === null ||
      teacherId === null ||
      this.saving() ||
      this.assignmentLoading() ||
      this.assignmentLoadFailed() ||
      this.firstAssignmentPending()
    ) {
      return;
    }

    this.saving.set(true);
    this.assignmentError.set('');
    this.addAssignment(subjectId, teacherId, false);
  }

  private addAssignment(subjectId: number, teacherId: number, closeOnSuccess: boolean): void {
    const role = this.leadProfessor() ? this.supportingRole : 'PROF';

    this.curriculum.assignTeacher(subjectId, teacherId, role).subscribe({
      next: (assignment) => {
        this.assignments.update((items) => [...items, assignment]);
        this.selectedTeacherId = null;
        this.firstAssignmentPending.set(false);

        if (closeOnSuccess) {
          this.finishSave(this.subjectDraft.studyProgramId);
        } else {
          this.saving.set(false);
        }
      },
      error: () => {
        this.saving.set(false);
        this.assignmentError.set(
          this.firstAssignmentPending()
            ? 'Predmet je sačuvan. Ponovite dodelu nastavnika.'
            : 'Dodela nastavnika nije uspela.',
        );
      },
    });
  }

  replaceLeadProfessor(): void {
    const lead = this.leadProfessor();
    const subjectId = this.editingId;
    const teacherId = this.selectedTeacherId;
    if (!lead || subjectId === null || teacherId === null || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.assignmentError.set('');

    this.curriculum.replaceLeadProfessor(lead.id, subjectId, teacherId).subscribe({
      next: (updated) => {
        this.assignments.update((items) =>
          items.map((item) => (item.id === updated.id ? updated : item)),
        );
        this.selectedTeacherId = null;
        this.saving.set(false);
      },
      error: () => {
        this.saving.set(false);
        this.assignmentError.set('Zamena glavnog profesora nije uspela.');
      },
    });
  }

  removeAssignment(id: number): void {
    if (this.saving() || this.assignments().length <= 1 || this.leadProfessor()?.id === id) {
      return;
    }

    this.saving.set(true);
    this.assignmentError.set('');

    this.curriculum.removeTeachingAssignment(id).subscribe({
      next: () => {
        this.assignments.update((items) => items.filter((item) => item.id !== id));
        this.saving.set(false);
      },
      error: () => {
        this.saving.set(false);
        this.assignmentError.set('Uklanjanje nastavnika nije uspelo.');
      },
    });
  }
  private openForm(form: 'program' | 'subject'): void {
    this.form.set(form);
    this.formError.set('');
    this.visible.set(true);
  }

  private finishSave(programId: number): void {
    this.saving.set(false);
    this.visible.set(false);
    this.loadPrograms(programId);
  }

  private saveFailed(): void {
    this.saving.set(false);
    this.formError.set('Čuvanje nije uspelo. Proverite unete podatke.');
  }

  private emptyProgram(): StudyProgramRequest {
    return {
      name: '',
      description: '',
      type: 'BACHELOR',
      noOfSemesters: 8,
      noOfStudents: 0,
      totalECTS: 240,
    };
  }

  private emptySubject(studyProgramId: number): SubjectRequest {
    return {
      name: '',
      description: '',
      studyYear: 1,
      semester: 'WINTER',
      ects: 6,
      studyProgramId,
    };
  }
}
