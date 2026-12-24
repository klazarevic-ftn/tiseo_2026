import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { TabsModule } from 'primeng/tabs';
import type { Subscription } from 'rxjs';
import { keycloak } from '../../keycloak';
import { Curriculum, type TeachingAssignment } from '../../services/curriculum';
import { AdminProfileEditor } from '../../components/admin-profile-editor/admin-profile-editor';
import { User, type TeachingStaff, type UserProfile } from '../../services/user';

@Component({
  selector: 'app-osoblje',
  imports: [TabsModule, AdminProfileEditor],
  templateUrl: './osoblje.html',
  styleUrl: './osoblje.scss',
})
export class Osoblje implements OnInit, OnDestroy {
  private user = inject(User);
  private curriculum = inject(Curriculum);
  private assignmentsRequest?: Subscription;

  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');

  staff = signal<TeachingStaff[]>([]);
  query = signal('');
  searchTerm = signal('');
  selectedStaff = signal<TeachingStaff | null>(null);
  assignments = signal<TeachingAssignment[] | null>(null);

  loading = signal(true);
  searchError = signal(false);
  assignmentsError = signal(false);

  roleLabels = { PROF: 'Profesor', TA: 'Asistent', DEMO: 'Demonstrator' };

  matches = computed(() => {
    const term = this.searchTerm();
    if (!term) {
      return [];
    }

    return this.staff().filter(({ user }) => {
      const name = [user.firstName, user.middleName, user.lastName].filter(Boolean).join(' ');
      return `${name} ${user.lastName} ${user.firstName} ${user.email}`
        .toLowerCase()
        .includes(term);
    });
  });

  ngOnInit(): void {
    if (!this.isAdmin) {
      return;
    }

    this.user.getTeachingStaff().subscribe({
      next: staff => {
        this.staff.set(staff.filter(item => !item.user.deleted));
        this.loading.set(false);
      },
      error: () => {
        this.searchError.set(true);
        this.loading.set(false);
      },
    });
  }

  updateQuery(value: string): void {
    this.query.set(value);
    this.searchTerm.set('');
    this.backToSearch();
  }

  search(event: Event): void {
    event.preventDefault();

    const term = this.query().trim().toLowerCase();
    if (term.length >= 2) {
      this.backToSearch();
      this.searchTerm.set(term);
    }
  }

  openProfile(staff: TeachingStaff): void {
    this.assignmentsRequest?.unsubscribe();
    this.selectedStaff.set(staff);
    this.assignments.set(null);
    this.assignmentsError.set(false);

    this.assignmentsRequest = this.curriculum.getTeachingAssignmentsByStaff(staff.id).subscribe({
      next: assignments => this.assignments.set(assignments),
      error: () => this.assignmentsError.set(true),
    });
  }

  backToSearch(): void {
    this.assignmentsRequest?.unsubscribe();
    this.selectedStaff.set(null);
  }

  applyProfile(profile: UserProfile): void {
    const updated = profile.staff;
    if (updated) {
      this.selectedStaff.set(updated);
      this.staff.update(items =>
        items.map(person => person.id === updated.id ? updated : person),
      );
    }
  }

  ngOnDestroy(): void {
    this.assignmentsRequest?.unsubscribe();
  }
}
