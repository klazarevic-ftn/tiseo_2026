import { DecimalPipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { keycloak } from '../../keycloak';
import { Curriculum, type Enrollment } from '../../services/curriculum';
import { Payment } from '../../services/payment';
import { User, type UserProfile } from '../../services/user';

@Component({
  imports: [DecimalPipe],
  selector: 'app-profil',
  styleUrl: './profil.scss',
  templateUrl: './profil.html',
})
export class Profil implements OnInit {
  private userService = inject(User);
  private payment = inject(Payment);
  private curriculum = inject(Curriculum);

  isStaff = keycloak.hasRealmRole('STAFF');
  enrollments = signal<Enrollment[] | null>(null);
  enrollmentError = signal(false);
  balances = signal<Partial<Record<number, number | null>>>({});

  profile = signal<UserProfile | null>(null);
  error = signal('');

  savingEmail = signal(false);
  emailSaved = signal(false);
  emailError = signal(false);

  ngOnInit(): void {
    this.userService.getMyProfile().subscribe({
      next: (data) => {
        this.profile.set(data);

        if (data.students.length > 0) {
          this.curriculum.getMyEnrollments().subscribe({
            next: (enrollments) => this.enrollments.set(enrollments),
            error: () => this.enrollmentError.set(true),
          });
        }

        for (const student of data.students) {
          this.payment.getBalance(student.id).subscribe({
            next: ({ balance }) => this.balances.update((current) => ({
              ...current,
              [student.id]: balance,
            })),
            error: () => this.balances.update((current) => ({
              ...current,
              [student.id]: null,
            })),
          });
        }
      },
      error: () => {
        this.error.set('Podaci o korisniku nisu dostupni.');
      },
    });
  }

  enrollmentsFor(studentId: number): Enrollment[] {
    return this.enrollments()?.filter((record) => record.studentId === studentId) ?? [];
  }

  saveEmail(email: string): void {
    if (this.savingEmail()) {
      return;
    }

    this.savingEmail.set(true);
    this.emailSaved.set(false);
    this.emailError.set(false);

    this.userService.updateMyEmail(email.trim()).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.savingEmail.set(false);
        this.emailSaved.set(true);
      },
      error: () => {
        this.savingEmail.set(false);
        this.emailError.set(true);
      },
    });
  }
}
