import { DatePipe, DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { TabsModule } from 'primeng/tabs';
import { Component, computed, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { SelectButtonModule } from 'primeng/selectbutton';
import { TableModule } from 'primeng/table';
import type { Subscription } from 'rxjs';
import { StudentSearch } from '../../components/student-search/student-search';
import { keycloak } from '../../keycloak';
import { Payment, type FinanceHistory } from '../../services/payment';
import { User, type Student } from '../../services/user';

@Component({
  imports: [DatePipe, DecimalPipe, FormsModule, NgTemplateOutlet, TabsModule, TableModule, StudentSearch],
  selector: 'app-finansije',
  styleUrl: './finansije.scss',
  templateUrl: './finansije.html',
})
export class Finansije implements OnInit {
  private user = inject(User);
  private payment = inject(Payment);
  private destroyRef = inject(DestroyRef);
  private historyRequest?: Subscription;

  profileStudentId = input<number | null>(null);
  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');

  students = signal<Student[]>([]);
  selectedStudentId = signal<number | null>(null);
  history = signal<FinanceHistory | null>(null);
  accountMissing = signal(false);
  status = signal('Učitavanje…');
  actionError = signal('');
  saving = signal(false);
  depositAmount: number | null = null;

  options = [
    { label: 'Uplate', value: 'Uplata' },
    { label: 'Troškovi', value: 'Trošak' },
    { label: 'Sve', value: 'Sve' },
  ];
  filter = signal<string | number | undefined>('Sve');

  rows = computed(() => {
    const entries = this.history()?.entries ?? [];
    const filter = this.filter();

    return filter === 'Sve'
      ? entries
      : entries.filter(entry =>
        entry.type === filter || (filter === 'Trošak' && entry.type === 'Povraćaj'),
      );
  });

  totalPaid = computed(() => (this.history()?.entries ?? [])
    .filter(entry => entry.type === 'Uplata')
    .reduce((total, entry) => total + entry.amount, 0));

  totalSpent = computed(() => (this.history()?.entries ?? [])
    .filter(entry => entry.type === 'Trošak' || entry.type === 'Povraćaj')
    .reduce((total, entry) => total - entry.amount, 0));

  ngOnInit(): void {
    if (this.isAdmin) {
      this.load(this.profileStudentId());
      return;
    }

    this.user.getMyProfile().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: profile => {
        this.students.set(profile.students);
        const student = profile.students[0];

        if (student) {
          this.load(student.id);
        } else {
          this.status.set('Finansijska kartica je dostupna studentima.');
        }
      },
      error: () => this.status.set('Podaci o korisniku nisu dostupni.'),
    });
  }

  load(studentId: number | null): void {
    this.historyRequest?.unsubscribe();

    if (studentId !== this.selectedStudentId()) {
      this.depositAmount = null;
      this.actionError.set('');
    }

    this.selectedStudentId.set(studentId);
    this.history.set(null);
    this.accountMissing.set(false);

    if (studentId === null) {
      this.status.set('Izaberite studenta.');
      return;
    }

    this.status.set('Učitavanje…');

    const request = this.isAdmin
      ? this.payment.getStudentHistory(studentId)
      : this.payment.getHistory(studentId);

    this.historyRequest = request.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: history => {
        this.history.set(history);
        this.status.set('');
      },
      error: response => {
        const missing = this.isAdmin && response.status === 404;
        this.accountMissing.set(missing);
        this.status.set(missing
          ? 'Student nema otvoren račun.'
          : 'Finansijska kartica nije dostupna.');
      },
    });
  }

  openAccount(): void {
    const studentId = this.selectedStudentId();

    if (!this.isAdmin || studentId === null || !this.accountMissing() || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.actionError.set('');

    this.payment.createAccount(studentId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.saving.set(false);
        if (this.selectedStudentId() === studentId) {
          this.load(studentId);
        }
      },
      error: response => {
        this.saving.set(false);
        if (this.selectedStudentId() === studentId) {
          if (response.status === 409) {
            this.load(studentId);
          } else {
            this.actionError.set('Otvaranje računa nije uspelo.');
          }
        }
      },
    });
  }

  saveDeposit(): void {
    const studentId = this.selectedStudentId();
    const amount = this.depositAmount;

    if (!this.isAdmin || studentId === null || !this.history() || this.saving()) {
      return;
    }

    if (amount === null || amount <= 0 || !/^\d{1,7}(\.\d{1,2})?$/.test(String(amount))) {
      this.actionError.set('Unesite pozitivan iznos sa najviše dve decimale.');
      return;
    }

    this.saving.set(true);
    this.actionError.set('');

    this.payment.recordDeposit(studentId, amount)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          if (this.selectedStudentId() === studentId) {
            this.depositAmount = null;
            this.load(studentId);
          }
        },
        error: response => {
          this.saving.set(false);
          if (this.selectedStudentId() === studentId) {
            this.actionError.set(response.status === 409
              ? 'Stanje računa premašuje dozvoljeni iznos.'
              : 'Evidentiranje uplate nije uspelo.');
          }
        },
      });
  }
}
