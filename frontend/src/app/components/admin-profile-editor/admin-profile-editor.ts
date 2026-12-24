import { Component, DestroyRef, inject, input, OnInit, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { User, type CreateUserRequest, type UserProfile } from '../../services/user';

@Component({
  selector: 'app-admin-profile-editor',
  imports: [FormsModule],
  template: `
    @if (draft(); as user) {
      <form #profileForm="ngForm" (ngSubmit)="save()">
        <table role="presentation">
          <tbody>
            @if (studentId() !== null) {
              <tr>
                <td><label for="admin-profile-index">Broj indeksa</label></td>
                <td>
                  <input id="admin-profile-index" name="index" required
                         [(ngModel)]="index" [disabled]="saving()">
                </td>
              </tr>
            }
            <tr>
              <td><label for="admin-profile-first-name">Ime</label></td>
              <td>
                <input id="admin-profile-first-name" name="firstName" required
                       [(ngModel)]="user.firstName" [disabled]="saving()">
              </td>
            </tr>
            <tr>
              <td><label for="admin-profile-middle-name">Srednje ime</label></td>
              <td>
                <input id="admin-profile-middle-name" name="middleName"
                       [(ngModel)]="user.middleName" [disabled]="saving()">
              </td>
            </tr>
            <tr>
              <td><label for="admin-profile-last-name">Prezime</label></td>
              <td>
                <input id="admin-profile-last-name" name="lastName" required
                       [(ngModel)]="user.lastName" [disabled]="saving()">
              </td>
            </tr>
            <tr>
              <td><label for="admin-profile-email">Email</label></td>
              <td>
                <input id="admin-profile-email" name="email" type="email" email required
                       [(ngModel)]="user.email" [disabled]="saving()">
              </td>
            </tr>
          </tbody>
        </table>

        <button type="submit" [disabled]="saving() || profileForm.invalid === true">
          Sačuvaj
        </button>
      </form>
    } @else if (!error()) {
      <p>Učitavanje profila…</p>
    }

    @if (error(); as message) {
      <p role="alert">{{ message }}</p>
    }
    @if (savedSuccessfully()) {
      <p role="status">Profil je sačuvan.</p>
    }
  `,
})
export class AdminProfileEditor implements OnInit {
  private users = inject(User);
  private destroyRef = inject(DestroyRef);

  userId = input.required<number>();
  studentId = input<number | null>(null);
  saved = output<UserProfile>();

  draft = signal<CreateUserRequest['user'] | null>(null);
  saving = signal(false);
  savedSuccessfully = signal(false);
  error = signal('');
  index = '';

  ngOnInit(): void {
    this.users.getUserProfile(this.userId())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ user, students }) => {
          this.draft.set({
            uci: user.uci,
            firstName: user.firstName,
            middleName: user.middleName,
            lastName: user.lastName,
            email: user.email,
          });
          this.index = students.find(student => student.id === this.studentId())?.index ?? '';
        },
        error: () => this.error.set('Učitavanje profila nije uspelo.'),
      });
  }

  save(): void {
    const user = this.draft();
    const studentId = this.studentId();
    if (!user || this.saving()) {
      return;
    }

    this.error.set('');
    this.savedSuccessfully.set(false);
    this.saving.set(true);

    this.users.updateUserProfile(
      this.userId(),
      { ...user, middleName: user.middleName?.trim() || null },
      studentId,
      studentId === null ? null : this.index.trim(),
    ).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: profile => {
        this.saving.set(false);
        this.savedSuccessfully.set(true);
        this.saved.emit(profile);
      },
      error: () => {
        this.saving.set(false);
        this.error.set('Čuvanje profila nije uspelo.');
      },
    });
  }
}
