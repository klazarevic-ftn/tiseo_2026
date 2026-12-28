import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal, computed } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { TableModule } from 'primeng/table';
import { finalize, forkJoin, map, of, switchMap, type Observable } from 'rxjs';
import { keycloak } from '../../keycloak';
import { Curriculum, type Subject } from '../../services/curriculum';
import { Scheduling, type Exam, type Semester } from '../../services/scheduling';
import { User } from '../../services/user';

@Component({
  selector: 'app-raspored-ispita',
  imports: [DatePipe, FormsModule, ButtonModule, TableModule],
  templateUrl: './raspored-ispita.html',
  styleUrl: './raspored-ispita.scss',
})
export class RasporedIspita implements OnInit {
  private curriculum = inject(Curriculum);
  private scheduling = inject(Scheduling);
  private users = inject(User);
  private destroyRef = inject(DestroyRef);

  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');
  semester: Semester = 'WINTER';
  from = '';

  exams = signal<Exam[] | null>(null);
  subjectNames = signal(new Map<number, string>());
  professorNames = signal(new Map<number, string>());
  busy = signal(false);
  lookupError = signal('');
  error = signal('');
  generationMessage = signal('');
  lastExamDate = signal<string | null>(null);
  unscheduled = signal<string[]>([]);

  roomFilter = signal<number | null>(null);
  professorFilter = signal<number | null>(null);

  examRooms = computed(
    () => new Map((this.exams() ?? []).map((exam) => [exam.room.id, exam.room.name])),
  );

  examProfessors = computed(() => [
    ...new Set((this.exams() ?? []).map((exam) => exam.teachingStaffId)),
  ]);

  filteredExams = computed(() => {
    const roomId = this.roomFilter();
    const professorId = this.professorFilter();

    return (this.exams() ?? []).filter(
      (exam) =>
        (roomId === null || exam.room.id === roomId) &&
        (professorId === null || exam.teachingStaffId === professorId),
    );
  });

  ngOnInit(): void {
    if (!this.isAdmin) return;

    const subjects = this.curriculum
      .getPrograms()
      .pipe(
        switchMap((programs) =>
          programs.length
            ? forkJoin(programs.map((program) => this.curriculum.getSubjects(program.id))).pipe(
              map((groups) => groups.flat()),
            )
            : of<Subject[]>([]),
        ),
      );

    forkJoin({ subjects, professors: this.users.getTeachingStaff() })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ subjects, professors }) => {
          this.subjectNames.set(new Map(subjects.map((subject) => [subject.id, subject.name])));
          this.professorNames.set(
            new Map(professors.map(({ id, user }) => [id, `${user.firstName} ${user.lastName}`])),
          );
        },
        error: () => this.lookupError.set('Učitavanje naziva predmeta i profesora nije uspelo.'),
      });
  }

  load(): void {
    if (!this.from || this.busy()) return;

    this.generationMessage.set('');
    this.lastExamDate.set(null);
    this.unscheduled.set([]);
    this.loadExams(this.scheduling.getExams(this.from));
  }

  generate(): void {
    if (!this.from || this.busy()) return;

    const { semester, from } = this;
    this.generationMessage.set('');
    this.lastExamDate.set(null);
    this.unscheduled.set([]);

    const request = this.scheduling.generateExams(semester, from).pipe(
      switchMap((result) => {
        this.generationMessage.set(`Generisano termina: ${result.created}.`);
        this.lastExamDate.set(result.lastExamDate);
        this.unscheduled.set(result.unscheduled);
        return this.scheduling.getExams(from);
      }),
    );

    this.loadExams(request);
  }

  private loadExams(request: Observable<Exam[]>): void {
    this.error.set('');
    this.exams.set(null);
    this.roomFilter.set(null);
    this.professorFilter.set(null);
    this.busy.set(true);

    request
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: (exams) => this.exams.set(exams),
        error: () =>
          this.error.set(
            this.generationMessage()
              ? 'Zahtev za generisanje je završen, ali učitavanje rasporeda nije uspelo.'
              : 'Zahtev za raspored ispita nije uspeo.',
          ),
      });
  }
}
