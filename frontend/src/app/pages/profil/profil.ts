import { Component, inject, OnInit, signal } from '@angular/core';
import { User, type UserProfile } from '../../services/user';
import { Payment } from '../../services/payment';

@Component({
  imports: [],
  selector: 'app-profil',
  styleUrl: './profil.scss',
  templateUrl: './profil.html',
})
export class Profil implements OnInit {
  private userService = inject(User);

  private payment = inject(Payment);
  balances = signal<Partial<Record<number, number | null>>>({});

  profile = signal<UserProfile | null>(null);
  error = signal('');

  ngOnInit(): void {
    this.userService.getMyProfile().subscribe({
      next: (data) => {
        this.profile.set(data);

        for (const student of data.students) {
          this.payment.getBalance(student.id).subscribe({
            next: ({ balance }) => this.balances.update(current => ({
              ...current,
              [student.id]: balance
            })),
            error: () => this.balances.update(current => ({
              ...current,
              [student.id]: null
            }))
          });
        }
      },
      error: () => {
        this.error.set('Podaci o korisniku nisu dostupni.');
      }
    });
  }
}
