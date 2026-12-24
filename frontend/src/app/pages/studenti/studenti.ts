import { Component, signal } from '@angular/core';
import { TabsModule } from 'primeng/tabs';
import { AdminProfileEditor } from '../../components/admin-profile-editor/admin-profile-editor';
import { StudentSearch } from '../../components/student-search/student-search';
import { keycloak } from '../../keycloak';
import type { StudentDetails } from '../../services/student';
import type { UserProfile } from '../../services/user';
import { Dokumenta } from '../dokumenta/dokumenta';

@Component({
  selector: 'app-studenti',
  imports: [StudentSearch, TabsModule, Dokumenta, AdminProfileEditor],
  templateUrl: './studenti.html',
  styleUrl: './studenti.scss',
})
export class Studenti {
  isAdmin = keycloak.hasRealmRole('ADMINISTRATOR');
  selectedStudent = signal<StudentDetails | null>(null);

  applyProfile(profile: UserProfile, studentId: number, search: StudentSearch): void {
    const updated = profile.students.find(student => student.id === studentId);
    if (updated) {
      this.selectedStudent.set(updated);
      search.results.update(results =>
        results.map(student => student.id === updated.id ? updated : student),
      );
    }
  }
}
