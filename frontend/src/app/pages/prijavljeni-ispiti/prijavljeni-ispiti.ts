import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { TableModule } from 'primeng/table';
import { forkJoin } from 'rxjs';
import { Curriculum } from '../../services/curriculum';
import { Scheduling, type ExamRegistration } from '../../services/scheduling';

@Component({
  selector: 'app-prijavljeni-ispiti',
  imports: [DatePipe, TableModule],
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

  ngOnInit(): void {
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
    this.selectedIds.update((ids) =>
      checked ? [...ids, registrationId] : ids.filter((id) => id !== registrationId),
    );
  }
}
