import { inject, Service } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { map } from 'rxjs';

export interface FinanceHistory {
  balance: number;
  entries: {
    id: string;
    type: 'Uplata' | 'Trošak' | 'Povraćaj';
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
      params: { studentId },
    });
  }

  getStudentHistory(studentId: number) {
    return this.http.get<FinanceHistory>('/api/student-accounts/history', {
      params: { studentId },
    });
  }

  getBalance(studentId: number) {
    return this.http.get<{ balance: number }>('/api/student-accounts/me', {
      params: { studentId },
    });
  }

  createAccount(studentId: number) {
    return this.http.post('/api/student-accounts', { studentId });
  }

  recordDeposit(studentId: number, amount: number) {
    return this.http.post('/api/payments', { studentId, amount });
  }

  getStudentBalance(studentId: number) {
    return this.http
      .get<{ balance: number }[]>('/api/student-accounts', { params: { studentId } })
      .pipe(map((accounts) => accounts[0] ?? null));
  }
}
