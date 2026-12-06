import { inject, Service } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface UserDetails {
  id: number;
  firstName: string;
  middleName: string | null;
  lastName: string;
  email: string;
  deleted: boolean;
}

export interface Student {
  id: number;
  index: string;
  user: UserDetails;
}

export interface TeachingStaff {
  id: number;
  user: UserDetails;
}

export interface Administrator {
  id: number;
  user: UserDetails;
}

export interface UserProfile {
  user: UserDetails;
  students: Student[];
  staff: TeachingStaff | null;
  administrator: Administrator | null;
}

@Service()
export class User {
  private http = inject(HttpClient);

  getMyProfile(): Observable<UserProfile> {
    return this.http.get<UserProfile>(
      '/api/users/me'
    );
  }

  getTeachingStaff() {
    return this.http.get<TeachingStaff[]>('/api/teaching-staff');
  }
}
