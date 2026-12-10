import { Component, inject, OnInit, signal } from '@angular/core';
import { Grading, type PublishedGrade } from '../../services/grading';
import { TableModule } from 'primeng/table';
import { DatePipe } from '@angular/common';

@Component({
  selector: 'app-polozeni-predmeti',
  templateUrl: './polozeni-predmeti.html',
  styleUrl: './polozeni-predmeti.scss',
  imports: [TableModule, DatePipe],
})
export class PolozeniPredmeti implements OnInit {
  private grading = inject(Grading);

  grades = signal<PublishedGrade[] | null>(null);
  error = signal(false);

  ngOnInit(): void {
    this.grading.getMyPassedGrades().subscribe({
      next: (grades) => this.grades.set(grades),
      error: () => this.error.set(true),
    });
  }
}
