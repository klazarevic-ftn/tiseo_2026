import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { CalendarOptions, EventInput, FullCalendarModule } from '@fullcalendar/angular';
import timeGridPlugin from '@fullcalendar/angular/timegrid';
import monarchPlugin from '@fullcalendar/angular/themes/monarch';
import { ButtonModule } from 'primeng/button';
import { TabsModule } from 'primeng/tabs';
import { forkJoin, map, of, tap, type Subscription } from 'rxjs';
import { keycloak } from '../../keycloak';
import { Curriculum, type StudyProgram, type Subject } from '../../services/curriculum';
import { Scheduling, type Lecture, type Room, type Semester } from '../../services/scheduling';

@Component({
  selector: 'app-raspored-i-realizacija',
  imports: [FormsModule, FullCalendarModule, ButtonModule, TabsModule],
  styleUrl: './raspored-i-realizacija.scss',
  templateUrl: './raspored-i-realizacija.html',
})
export class RasporedIRealizacija implements OnInit {
  private curriculum = inject(Curriculum);
  private scheduling = inject(Scheduling);
  private destroyRef = inject(DestroyRef);
  private scheduleRequest?: Subscription;

  private subjects = signal<Subject[]>([]);
  private subjectsById = computed(
    () => new Map(this.subjects().map((subject) => [subject.id, subject])),
  );

  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');
  isStudent = keycloak.hasRealmRole('STUDENT');
  tab: 'rooms' | 'programs' = 'rooms';
  semester: Semester = 'WINTER';
  roomId: number | null = null;
  programId: number | null = null;
  studyYear = 1;

  rooms = signal<Room[]>([]);
  programs = signal<StudyProgram[]>([]);
  lectures = signal<Lecture[]>([]);
  loading = signal(false);
  generating = signal(false);
  setupError = signal('');
  scheduleError = signal('');
  generationMessage = signal('');

  private readonly weekdays = [
    'Nedelja',
    'Ponedeljak',
    'Utorak',
    'Sreda',
    'Četvrtak',
    'Petak',
    'Subota',
  ];

  calendarOptions: CalendarOptions = {
    plugins: [monarchPlugin, timeGridPlugin],
    initialView: 'timeGridWeek',
    initialDate: '2026-01-05',
    headerToolbar: false,
    firstDay: 1,
    weekends: false,
    allDaySlot: false,
    slotMinTime: '07:00:00',
    slotMaxTime: '21:00:00',
    slotDuration: '00:30:00',
    slotHeaderInterval: '00:30:00',
    slotHeaderFormat: { hour: '2-digit', minute: '2-digit', hour12: false },
    eventTimeFormat: { hour: '2-digit', minute: '2-digit', hour12: false },
    dayHeaderContent: ({ date }) => this.weekdays[date.getDay()],
    displayEventEnd: true,
    height: 640,
  };

  events = computed<EventInput[]>(() =>
    this.lectures().map((lecture) => {
      const day = new Date(`${lecture.startTime.slice(0, 10)}T00:00:00Z`).getUTCDay();
      const date = `2026-01-${String(day + 4).padStart(2, '0')}`;
      const subject = this.subjectsById().get(lecture.subjectId);
      const subjectName = subject?.name ?? `Predmet #${lecture.subjectId}`;
      const programName = subject?.studyProgram.name;
      const type = lecture.type === 'THEORY' ? 'Teorija' : 'Praktična nastava';

      return {
        id: String(lecture.id),
        title: [
          subjectName,
          type,
          this.isAdmin && this.tab === 'rooms' ? programName : lecture.room.name,
        ]
          .filter(Boolean)
          .join('\n'),
        start: date + lecture.startTime.slice(10),
        end: date + lecture.endTime.slice(10),
        extendedProps: { studyYear: subject?.studyYear },
      };
    }),
  );

  calendarGroups = computed(() => {
    const events = this.events();

    if (!this.isStudent) {
      return [{ year: null, events }];
    }

    const semesters = this.subjects()[0]?.studyProgram.noOfSemesters ?? 0;
    const years = Math.ceil(semesters / 2);

    return Array.from({ length: years }, (_, index) => {
      const year = index + 1;

      return {
        year,
        events: events.filter((event) => event.extendedProps?.['studyYear'] === year),
      };
    });
  });

  get timetableTitle(): string {
    let semester = this.semester;

    if (this.isStudent) {
      const [day, month] = new Intl.DateTimeFormat('en-GB', {
        timeZone: 'Europe/Belgrade',
        day: '2-digit',
        month: '2-digit',
      })
        .format(new Date())
        .split('/')
        .map(Number);

      if (month >= 6 && month <= 9) {
        return 'Raspored nastave';
      }

      semester = (month === 2 && day >= 15) || (month >= 3 && month <= 5) ? 'SUMMER' : 'WINTER';
    }

    return `Raspored nastave - ${semester === 'WINTER' ? 'Zimski semestar' : 'Letnji semestar'}`;
  }

  ngOnInit(): void {
    if (this.isStudent) {
      this.loadSchedule();
      return;
    }

    if (!this.isAdmin) return;

    forkJoin({
      rooms: this.scheduling.getRooms(),
      programs: this.curriculum.getPrograms(),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ rooms, programs }) => {
          this.rooms.set(rooms);
          this.programs.set(programs);

          const subjects = programs.length
            ? forkJoin(programs.map((program) => this.curriculum.getSubjects(program.id))).pipe(
                map((groups) => groups.flat()),
              )
            : of<Subject[]>([]);

          subjects.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
            next: (items) => this.subjects.set(items),
            error: () => this.setupError.set('Učitavanje naziva predmeta nije uspelo.'),
          });
        },
        error: () => this.setupError.set('Učitavanje učionica i programa nije uspelo.'),
      });
  }

  studyYears(): number[] {
    const program = this.programs().find((item) => item.id === this.programId);
    return Array.from({ length: (program?.noOfSemesters ?? 0) / 2 }, (_, index) => index + 1);
  }

  changeTab(tab: string | number | undefined): void {
    this.tab = tab === 'programs' ? 'programs' : 'rooms';
    this.loadSchedule();
  }

  changeProgram(programId: number | null): void {
    this.programId = programId;
    this.studyYear = 1;
    this.loadSchedule();
  }

  loadSchedule(): void {
    this.scheduleRequest?.unsubscribe();
    this.lectures.set([]);
    this.scheduleError.set('');
    this.loading.set(false);

    const request = this.isStudent
      ? forkJoin({
          subjects: this.curriculum.getMyProgramSubjects(),
          lectures: this.scheduling.getMine(),
        }).pipe(
          tap(({ subjects }) => this.subjects.set(subjects)),
          map(({ lectures }) => lectures),
        )
      : this.tab === 'rooms'
        ? this.roomId === null
          ? null
          : this.scheduling.getByRoom(this.roomId, this.semester)
        : this.programId === null
          ? null
          : this.scheduling.getByProgram(this.programId, this.studyYear, this.semester);
    if (!request) return;

    this.loading.set(true);
    this.scheduleRequest = request.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (lectures) => {
        this.lectures.set(lectures);
        this.loading.set(false);
      },
      error: () => {
        this.scheduleError.set('Učitavanje rasporeda nije uspelo.');
        this.loading.set(false);
      },
    });
  }

  generate(): void {
    this.generating.set(true);
    this.generationMessage.set('');

    this.scheduling
      .generate(this.semester)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (result) => {
          this.generating.set(false);
          this.generationMessage.set(
            result.unscheduled.length
              ? result.unscheduled.join(' ')
              : `Generisano termina: ${result.created}.`,
          );
          this.loadSchedule();
        },
        error: (error) => {
          this.generating.set(false);
          this.generationMessage.set(
            error.status === 409
              ? 'Raspored za ovaj semestar je već generisan.'
              : 'Generisanje rasporeda nije uspelo.',
          );
        },
      });
  }
}
