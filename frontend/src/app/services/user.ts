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

export interface CreateUserRequest {
  type: 'STUDENT' | 'STAFF';
  username: string;
  password: string;
  index: string | null;
  user: {
    uci: string;
    firstName: string;
    middleName: string | null;
    lastName: string;
    email: string;
  };
}

@Service()
export class User {
  private http = inject(HttpClient);

  getMyProfile(): Observable<UserProfile> {
    return this.http.get<UserProfile>('/api/users/me');
  }

  createUser(request: CreateUserRequest) {
    return this.http.post<UserProfile>('/api/users', request);
  }

  getTeachingStaff() {
    return this.http.get<TeachingStaff[]>('/api/teaching-staff');
  }

  getUserProfile(userId: number) {
    return this.http.get<UserProfile & { user: UserDetails & { uci: string } }>(
      `/api/users/${userId}`,
    );
  }

  updateUserProfile(
    userId: number,
    user: CreateUserRequest['user'],
    studentId: number | null,
    index: string | null,
  ) {
    return this.http.put<UserProfile>(`/api/users/${userId}`, {
      user,
      studentId,
      index,
    });
  }

  updateMyEmail(email: string): Observable<UserProfile> {
    return this.http.put<UserProfile>('/api/users/me', { email });
  }
}
