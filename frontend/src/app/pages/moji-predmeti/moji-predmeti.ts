import { Component, inject, OnInit, signal } from '@angular/core';
import { keycloak } from '../../keycloak';
import { Curriculum, type TeachingAssignment } from '../../services/curriculum';

@Component({
  selector: 'app-moji-predmeti',
  templateUrl: './moji-predmeti.html',
  styleUrl: './moji-predmeti.scss',
})
export class MojiPredmeti implements OnInit {
  private curriculum = inject(Curriculum);

  isStaff = keycloak.hasRealmRole('STAFF');
  assignments = signal<TeachingAssignment[] | null>(null);
  error = signal(false);

  roleLabels = {
    PROF: 'Profesor',
    TA: 'Asistent',
    DEMO: 'Demonstrator',
  };

  ngOnInit(): void {
    if (this.isStaff) {
      this.curriculum.getMyTeachingAssignments().subscribe({
        next: assignments => this.assignments.set(assignments),
        error: () => this.error.set(true),
      });
    }
  }
}
