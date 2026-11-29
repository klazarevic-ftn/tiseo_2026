import { inject, Service } from '@angular/core';
import { HttpClient } from '@angular/common/http';

export interface FinanceHistory {
  balance: number;
  entries: {
    id: string;
    type: 'Uplata' | 'Trošak';
    description: string;
    date: string;
    amount: number;
  }[];
}

@Service()
export class Payment {
  private http = inject(HttpClient);

  getHistory(studentId: number) {
    return this.http.get<FinanceHistory>('/api/student-accounts/me/history', {
      params: { studentId }
    });
  }

  getStudentHistory(studentId: number) {
    return this.http.get<FinanceHistory>('/api/student-accounts/history', {
      params: { studentId }
    });
  }

  getBalance(studentId: number) {
    return this.http.get<{ balance: number }>('/api/student-accounts/me', {
      params: { studentId }
    });
  }
}
