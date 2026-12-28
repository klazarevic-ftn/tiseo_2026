import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { TableModule } from 'primeng/table';
import { forkJoin, of, switchMap } from 'rxjs';
import { Curriculum } from '../../services/curriculum';
import { Payment } from '../../services/payment';
import { Scheduling, type Exam } from '../../services/scheduling';
import { User } from '../../services/user';

@Component({
  selector: 'app-prijava-ispita',
  imports: [DatePipe, DecimalPipe, TableModule],
  templateUrl: './prijava-ispita.html',
  styleUrl: './prijava-ispita.scss',
})
export class PrijavaIspita implements OnInit {
  private scheduling = inject(Scheduling);
  private curriculum = inject(Curriculum);
  private user = inject(User);
  private payment = inject(Payment);

  profileStudentId = input<number>();

  exams = signal<Exam[]>([]);
  subjectNames = signal(new Map<number, string>());
  registeredIds = signal(new Set<number>());
  selectedIds = signal<number[]>([]);
  balance = signal<number | null>(null);
  loading = signal(true);
  error = signal(false);
  submitting = signal(false);
  actionError = signal('');

  fee = 200;
  total = computed(() => this.selectedIds().length * this.fee);

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    const studentId = this.profileStudentId();
    const requests = studentId === undefined
      ? {
        exams: this.scheduling.getMyExams(),
        registrations: this.scheduling.getMyExamRegistrations(),
        subjects: this.curriculum.getMyUnpassedSubjects(),
      }
      : {
        exams: this.scheduling.getStudentExams(studentId),
        registrations: this.scheduling.getStudentExamRegistrations(studentId),
        subjects: this.curriculum.getStudentUnpassedSubjects(studentId),
      };

    this.loading.set(true);
    this.error.set(false);
    this.balance.set(null);

    forkJoin(requests).subscribe({
      next: ({ exams, registrations, subjects }) => {
        this.subjectNames.set(new Map(subjects.map((subject) => [subject.id, subject.name])));
        this.registeredIds.set(new Set(registrations.map((registration) => registration.examId)));
        this.exams.set(exams);
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });

    const balanceRequest = studentId === undefined
      ? this.user.getMyProfile().pipe(
        switchMap((profile) => {
          const student = profile.students[0];
          return student ? this.payment.getBalance(student.id) : of(null);
        }),
      )
      : this.payment.getStudentBalance(studentId);

    balanceRequest.subscribe({
      next: (result) => this.balance.set(result?.balance ?? null),
      error: () => this.balance.set(null),
    });
  }

  toggleExam(examId: number, checked: boolean): void {
    this.actionError.set('');
    this.selectedIds.update((ids) =>
      checked ? [...ids, examId] : ids.filter((id) => id !== examId),
    );
  }

  register(): void {
    const examIds = this.selectedIds();
    const balance = this.balance();
    const total = this.total();
    const studentId = this.profileStudentId();

    if (this.submitting() || examIds.length === 0 || balance === null) {
      return;
    }

    if (balance < total) {
      window.alert('Nema dovoljno sredstava za prijavu izabranih ispita.');
      return;
    }

    const format = new Intl.NumberFormat('en-US', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    });

    if (
      !window.confirm(
        `Prijaviti izabrane ispite?\n\n` +
        `Ukupno za prijavu: ${format.format(total)} RSD\n` +
        `Preostalo stanje: ${format.format(balance - total)} RSD`,
      )
    ) {
      return;
    }

    this.actionError.set('');
    this.submitting.set(true);

    const request = studentId === undefined
      ? this.scheduling.registerExams(examIds)
      : this.scheduling.registerStudentExams(studentId, examIds);

    request.subscribe({
      next: () => {
        this.selectedIds.set([]);
        this.submitting.set(false);
        this.load();
      },
      error: () => {
        this.submitting.set(false);
        this.actionError.set('Prijava ispita nije uspela.');
      },
    });
  }
}
