import { Component, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import type { Subscription } from 'rxjs';
import studyProgramOptions from './study-program-options.json';
import { Modal } from '../../components/modal/modal';
import { keycloak } from '../../keycloak';
import {
  Curriculum,
  type StudyProgram,
  type StudyProgramRequest,
  type Subject,
  type SubjectRequest,
} from '../../services/curriculum';

@Component({
  selector: 'app-studije',
  imports: [FormsModule, ButtonModule, Modal],
  templateUrl: './studije.html',
  styleUrl: './studije.scss',
})
export class Studije implements OnInit, OnDestroy {
  private curriculum = inject(Curriculum);
  private subjectRequest?: Subscription;

  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');
  programs = signal<StudyProgram[]>([]);
  subjects = signal<Subject[]>([]);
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
    if (!program) {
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
    if (this.saving()) {
      return;
    }

    this.saving.set(true);
    this.formError.set('');
    this.curriculum.saveSubject(this.subjectDraft, this.editingId).subscribe({
      next: (subject) => this.finishSave(subject.studyProgram.id),
      error: () => this.saveFailed(),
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
