import { formatDate, NgTemplateOutlet } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TableModule } from 'primeng/table';
import { TabsModule } from 'primeng/tabs';
import { Curriculum, type StudyProgram } from '../../services/curriculum';
import { Payment } from '../../services/payment';
import { User, type CreateUserRequest } from '../../services/user';

@Component({
  selector: 'app-novi-korisnik',
  imports: [FormsModule, TableModule, TabsModule, NgTemplateOutlet],
  templateUrl: './novi-korisnik.html',
  styleUrl: './novi-korisnik.scss',
})
export class NoviKorisnik implements OnInit {
  private users = inject(User);
  private curriculum = inject(Curriculum);
  private payment = inject(Payment);

  form: CreateUserRequest = this.emptyForm();
  studyProgramId: number | null = null;

  programs = signal<StudyProgram[]>([]);
  programError = signal(false);
  saving = signal(false);
  pendingStudentId = signal<number | null>(null);
  error = signal('');
  success = signal('');

  ngOnInit(): void {
    this.curriculum.getPrograms().subscribe({
      next: (programs) => this.programs.set(programs),
      error: () => this.programError.set(true),
    });
  }

  submit(): void {
    if (this.saving()) {
      return;
    }

    this.error.set('');
    this.success.set('');

    const programId = this.form.type === 'STUDENT' ? this.studyProgramId : null;
    const startDate = formatDate(new Date(), 'yyyy-MM-dd', 'en-US');

    if (this.form.type === 'STUDENT' && programId === null) {
      this.error.set('Izaberite studijski program.');
      return;
    }

    this.saving.set(true);

    const pendingId = this.pendingStudentId();
    if (pendingId !== null && programId !== null) {
      this.enroll(pendingId, programId, startDate);
      return;
    }

    this.users
      .createUser({
        ...this.form,
        password: this.form.user.uci,
        index: this.form.type === 'STUDENT' ? this.form.index : null,
        user: { ...this.form.user, middleName: this.form.user.middleName || null },
      })
      .subscribe({
        next: (profile) => {
          if (programId === null) {
            this.finish('Nastavno osoblje je kreirano.');
            return;
          }

          const studentId = profile.students[0].id;
          this.pendingStudentId.set(studentId);
          this.form.password = '';
          this.enroll(studentId, programId, startDate);
        },
        error: () => {
          this.saving.set(false);
          this.error.set('Kreiranje korisnika nije uspelo.');
        },
      });
  }

  selectType(value: string | number | undefined): void {
    if (this.saving() || this.pendingStudentId() !== null
      || (value !== 'STUDENT' && value !== 'STAFF')) {
      return;
    }

    this.form.type = value;
    this.error.set('');
    this.success.set('');
  }

  private enroll(studentId: number, programId: number, startDate: string): void {
    this.curriculum.createEnrollment(studentId, programId, startDate).subscribe({
      next: () => this.openAccount(studentId),
      error: () => {
        this.saving.set(false);
        this.error.set('Student je kreiran, ali upis nije uspeo. Pokušajte ponovo.');
      },
    });
  }

  private openAccount(studentId: number): void {
    this.payment.createAccount(studentId).subscribe({
      next: () => this.finish('Student je kreiran i upisan. Račun je otvoren.'),
      error: () => {
        this.finish('Student je kreiran i upisan.');
        this.error.set(
          'Otvaranje računa nije potvrđeno. Proverite račun u kartici „Finansijska kartica”.',
        );
      },
    });
  }

  private finish(message: string): void {
    const type = this.form.type;
    this.pendingStudentId.set(null);
    this.form = { ...this.emptyForm(), type };
    this.studyProgramId = null;
    this.saving.set(false);
    this.success.set(message);
  }

  private emptyForm(): CreateUserRequest {
    return {
      type: 'STUDENT',
      username: '',
      password: '',
      index: null,
      user: { uci: '', firstName: '', middleName: null, lastName: '', email: '' },
    };
  }
}
