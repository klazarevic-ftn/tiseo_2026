import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SelectButtonModule } from 'primeng/selectbutton';
import { Payment, type FinanceHistory } from '../../services/payment';
import { User, type Student } from '../../services/user';
import { TableModule } from 'primeng/table';
import type { Subscription } from 'rxjs';
import { StudentSearch } from '../../components/student-search/student-search';
import { keycloak } from '../../keycloak';

@Component({
  imports: [DatePipe, DecimalPipe, FormsModule, SelectButtonModule,TableModule, StudentSearch],
  selector: 'app-finansije',
  styleUrl: './finansije.scss',
  templateUrl: './finansije.html'
})
export class Finansije implements OnInit {
  private user = inject(User);
  private payment = inject(Payment);

  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');
  private historyRequest?: Subscription;

  students = signal<Student[]>([]);
  history = signal<FinanceHistory | null>(null);
  status = signal('Učitavanje…');

  options = [
    { label: 'Uplate', value: 'Uplata' },
    { label: 'Troškovi', value: 'Trošak' },
    { label: 'Sve', value: 'Sve' }
  ];
  filter = signal('Sve');

  rows = computed(() => {
    const entries = this.history()?.entries ?? [];
    return this.filter() === 'Sve'
      ? entries
      : entries.filter(entry => entry.type === this.filter());
  });

  totalPaid = computed(() => (this.history()?.entries ?? [])
    .filter(entry => entry.type === 'Uplata')
    .reduce((total, entry) => total + entry.amount, 0));

  totalSpent = computed(() => (this.history()?.entries ?? [])
    .filter(entry => entry.type === 'Trošak')
    .reduce((total, entry) => total - entry.amount, 0));

  ngOnInit(): void {

    if (this.isAdmin) {
      this.status.set('Izaberite studenta.');
      return;
    }

    this.user.getMyProfile().subscribe({
      next: profile => {
        this.students.set(profile.students);
        const student = profile.students[0];

        if (student) {
          this.load(student.id);
        } else {
          this.status.set('Finansijska kartica je dostupna studentima.');
        }
      },
      error: () => this.status.set('Podaci o korisniku nisu dostupni.')
    });
  }

  load(studentId: number | null): void {
    this.historyRequest?.unsubscribe();
    this.history.set(null);

    if (studentId === null) {
      this.status.set('Izaberite studenta.');
      return;
    }

    this.status.set('Učitavanje…');

    const request = this.isAdmin
      ? this.payment.getStudentHistory(studentId)
      : this.payment.getHistory(studentId);

    this.historyRequest = request.subscribe({
      next: history => {
        this.history.set(history);
        this.status.set('');
      },
      error: () => this.status.set('Finansijska kartica nije dostupna.')
    });
  }
}
