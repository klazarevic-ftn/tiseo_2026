import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';

export interface Enrollment {
  id: number;
  studentId: number;
  studyProgram: { name: string };
}

@Service()
export class Curriculum {
  private http = inject(HttpClient);

  getMyEnrollments() {
    return this.http.get<Enrollment[]>('/api/enrollments/me');
  }
}
