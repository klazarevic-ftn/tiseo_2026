import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { TableModule } from 'primeng/table';
import { forkJoin } from 'rxjs';
import { Curriculum } from '../../services/curriculum';
import { Scheduling, type ExamRegistration } from '../../services/scheduling';

@Component({
  selector: 'app-prijavljeni-ispiti',
  imports: [DatePipe, DecimalPipe, TableModule],
  templateUrl: './prijavljeni-ispiti.html',
  styleUrl: './prijavljeni-ispiti.scss',
})
export class PrijavljeniIspiti implements OnInit {
  private scheduling = inject(Scheduling);
  private curriculum = inject(Curriculum);

  registrations = signal<ExamRegistration[]>([]);
  subjectNames = signal(new Map<number, string>());
  selectedIds = signal<number[]>([]);
  loading = signal(true);
  error = signal(false);
  submitting = signal(false);
  actionError = signal('');

  fee = 200;
  refundTotal = computed(() => this.selectedIds().length * this.fee);

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.loading.set(true);
    this.error.set(false);

    forkJoin({
      registrations: this.scheduling.getMyExamRegistrations(),
      subjects: this.curriculum.getMyProgramSubjects(),
    }).subscribe({
      next: ({ registrations, subjects }) => {
        this.subjectNames.set(new Map(subjects.map((subject) => [subject.id, subject.name])));
        this.registrations.set(registrations);
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });
  }

  toggleRegistration(registrationId: number, checked: boolean): void {
    this.actionError.set('');
    this.selectedIds.update((ids) =>
      checked ? [...ids, registrationId] : ids.filter((id) => id !== registrationId),
    );
  }

  withdraw(): void {
    const registrationIds = this.selectedIds();

    if (this.submitting() || registrationIds.length === 0) {
      return;
    }

    const refund = this.refundTotal().toLocaleString('en-US', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    });

    if (!window.confirm(`Odjaviti izabrane ispite?\n\nUkupno za povraćaj: ${refund} RSD`)) {
      return;
    }

    this.actionError.set('');
    this.submitting.set(true);
    this.scheduling.withdrawExams(registrationIds).subscribe({
      next: () => {
        this.selectedIds.set([]);
        this.submitting.set(false);
        this.load();
      },
      error: () => {
        this.submitting.set(false);
        this.actionError.set('Odjava ispita nije uspela.');
      },
    });
  }
}
