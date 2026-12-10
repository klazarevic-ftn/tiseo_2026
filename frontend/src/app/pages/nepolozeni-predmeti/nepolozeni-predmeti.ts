import { Component, inject, OnInit, signal } from '@angular/core';
import { Curriculum, type Subject } from '../../services/curriculum';
import { TableModule } from 'primeng/table';

@Component({
  selector: 'app-nepolozeni-predmeti',
  templateUrl: './nepolozeni-predmeti.html',
  styleUrl: './nepolozeni-predmeti.scss',
  imports: [TableModule],
})
export class NepolozeniPredmeti implements OnInit {
  private curriculum = inject(Curriculum);

  subjects = signal<Subject[] | null>(null);
  error = signal(false);

  ngOnInit(): void {
    this.curriculum.getMyUnpassedSubjects().subscribe({
      next: (subjects) => this.subjects.set(subjects),
      error: () => this.error.set(true),
    });
  }
}
