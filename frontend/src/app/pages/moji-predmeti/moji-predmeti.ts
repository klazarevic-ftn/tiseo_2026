import { Component, inject, OnInit, signal } from '@angular/core';
import type { Subscription } from 'rxjs';
import { Modal } from '../../components/modal/modal';
import { keycloak } from '../../keycloak';
import {
  Curriculum,
  type StudentSummary,
  type Subject,
  type TeachingAssignment,
} from '../../services/curriculum';

@Component({
  selector: 'app-moji-predmeti',
  imports: [Modal],
  templateUrl: './moji-predmeti.html',
  styleUrl: './moji-predmeti.scss',
})
export class MojiPredmeti implements OnInit {
  private curriculum = inject(Curriculum);
  private rosterRequest?: Subscription;

  isStaff = keycloak.hasRealmRole('STAFF');
  assignments = signal<TeachingAssignment[] | null>(null);
  error = signal(false);

  selectedSubject = signal<Subject | null>(null);
  students = signal<StudentSummary[] | null>(null);
  rosterError = signal(false);

  assessmentTitle = signal('');
  assessmentVisible = signal(false);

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

  openRoster(subject: Subject): void {
    this.rosterRequest?.unsubscribe();
    this.selectedSubject.set(subject);
    this.students.set(null);
    this.rosterError.set(false);

    this.rosterRequest = this.curriculum.getStudentsForSubject(subject.id).subscribe({
      next: students => this.students.set(students),
      error: () => this.rosterError.set(true),
    });
  }

  openAssessments(student: StudentSummary): void {
    this.assessmentTitle.set(`${student.lastName} ${student.firstName}`);
    this.assessmentVisible.set(true);
  }
}
