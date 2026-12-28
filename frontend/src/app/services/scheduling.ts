import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { type Subject } from './curriculum';

export type Semester = Subject['semester'];

export interface Room {
  id: number;
  name: string;
}

export interface Lecture {
  id: number;
  subjectId: number;
  startTime: string;
  endTime: string;
  type: 'THEORY' | 'PRACTICAL';
  room: Room;
}

export interface Exam {
  id: number;
  subjectId: number;
  teachingStaffId: number;
  startTime: string;
  endTime: string;
  room: Room;
}

interface ScheduleResult {
  created: number;
  unscheduled: string[];
}

interface ExamScheduleResult extends ScheduleResult {
  lastExamDate: string | null;
}

export interface ExamRegistration {
  registrationId: number;
  examId: number;
  subjectId: number;
  startTime: string;
  roomName: string;
  teachingStaffId: number;
}

@Service()
export class Scheduling {
  private http = inject(HttpClient);

  getRooms() {
    return this.http.get<Room[]>('/api/rooms');
  }

  generate(semester: Semester) {
    return this.http.post<ScheduleResult>('/api/lectures/generate', { semester });
  }

  getExams(from: string) {
    return this.http.get<Exam[]>('/api/exams', {
      params: { from },
    });
  }

  getMyExams() {
    return this.http.get<Exam[]>('/api/exams/me');
  }

  getMyExamRegistrations() {
    return this.http.get<ExamRegistration[]>('/api/exam-registrations/me');
  }

  registerExams(examIds: number[]) {
    return this.http.post<void>('/api/exam-registrations/me', { examIds });
  }

  withdrawExams(registrationIds: number[]) {
    return this.http.post<void>('/api/exam-registrations/me/withdraw', { registrationIds });
  }

  generateExams(semester: Semester, from: string) {
    return this.http.post<ExamScheduleResult>('/api/exams/generate', {
      semester,
      from,
    });
  }

  getByProgram(programId: number, studyYear: number, semester: Semester) {
    return this.http.get<Lecture[]>('/api/lectures/by-program', {
      params: { programId, studyYear, semester },
    });
  }

  getMine() {
    return this.http.get<Lecture[]>('/api/lectures/me');
  }

  getAssignedExams(subjectId: number) {
    return this.http.get<Pick<Exam, 'id' | 'startTime'>[]>('/api/exams/assigned', {
      params: { subjectId },
    });
  }

  getByRoom(roomId: number, semester: Semester) {
    const today = new Date();
    const year = today.getFullYear();
    const academicYear = today.getMonth() >= 9 ? year : year - 1;
    const winter = semester === 'WINTER';

    const semesterYear = winter ? academicYear : academicYear + 1;
    const startMonth = winter ? 9 : 1;
    const startDay = winter ? 1 : 15;
    const end = new Date(winter ? academicYear + 1 : semesterYear, winter ? 1 : 5, winter ? 15 : 1);

    const monday = new Date(Date.UTC(semesterYear + (today >= end ? 1 : 0), startMonth, startDay));
    monday.setUTCDate(monday.getUTCDate() + ((8 - monday.getUTCDay()) % 7));

    const sunday = new Date(monday);
    sunday.setUTCDate(monday.getUTCDate() + 6);

    return this.http.get<Lecture[]>('/api/lectures', {
      params: {
        roomId,
        from: `${monday.toISOString().slice(0, 10)}T00:00:00`,
        to: `${sunday.toISOString().slice(0, 10)}T23:59:59`,
      },
    });
  }

  getStudentExams(studentId: number) {
    return this.http.get<Exam[]>(`/api/exams/students/${studentId}`);
  }

  getStudentExamRegistrations(studentId: number) {
    return this.http.get<ExamRegistration[]>(`/api/exam-registrations/students/${studentId}`);
  }

  registerStudentExams(studentId: number, examIds: number[]) {
    return this.http.post<void>(`/api/exam-registrations/students/${studentId}`, { examIds });
  }

  withdrawStudentExams(studentId: number, registrationIds: number[]) {
    return this.http.post<void>(
      `/api/exam-registrations/students/${studentId}/withdraw`,
      { registrationIds },
    );
  }
}
