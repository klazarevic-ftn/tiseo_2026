import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';

export interface Assessment {
  id: number;
  subjectId: number;
  type: 'PROJECT' | 'PRESENTATION' | 'PAPER' | 'TEST' | 'EXAM';
  maxPoints: number;
  minPoints: number;
}

export type CourseworkType = Exclude<Assessment['type'], 'EXAM'>;

export interface StudentAssessment {
  id: number;
  studentId: number;
  assessment: Assessment;
  points: number;
  graded?: boolean;
}

export interface PublishedGrade {
  id: number;
  studentId: number;
  subjectId: number;
  subjectName: string;
  value: number;
  passedOn: string | null;
  professorName: string | null;
}

export interface ExamAttemptRow {
  registrationId: number;
  studentId: number;
  attemptId: number | null;
  assessmentId: number | null;
  points: number | null;
}

@Service()
export class Grading {
  private http = inject(HttpClient);

  getMyPassedGrades() {
    return this.http.get<PublishedGrade[]>('/api/grades/me/passed');
  }

  getAssessments(subjectId: number) {
    return this.http.get<Assessment[]>('/api/assessments', {
      params: { subjectId },
    });
  }

  getAssessmentResults(subjectId: number, assessmentId: number) {
    return this.http.get<StudentAssessment[]>('/api/student-assessments', {
      params: { subjectId, assessmentId },
    });
  }

  createCourseworkAssessment(subjectId: number, type: CourseworkType, maxPoints: number) {
    return this.http.post<Assessment>('/api/assessments', {
      subjectId,
      type,
      maxPoints,
    });
  }

  getStudentAssessments(studentId: number, subjectId: number) {
    return this.http.get<StudentAssessment[]>('/api/student-assessments', {
      params: { studentId, subjectId },
    });
  }

  saveCourseworkPoints(studentId: number, subjectId: number, assessmentId: number, points: number) {
    return this.http.post<StudentAssessment>('/api/student-assessments', {
      studentId,
      subjectId,
      assessmentId,
      points,
    });
  }

  saveExamPoints(attemptId: number, subjectId: number, points: number) {
    return this.http.put<void>(`/api/exam-attempts/${attemptId}/points`, {
      subjectId,
      points,
    });
  }

  publishGrade(attemptId: number, subjectId: number, subjectName: string) {
    return this.http.put<PublishedGrade>(`/api/grades/attempts/${attemptId}/publish`, {
      subjectId,
      subjectName,
    });
  }

  getExamRoster(examId: number) {
    return this.http.get<ExamAttemptRow[]>(`/api/exam-attempts/exam/${examId}`);
  }

  createExamAssessment(subjectId: number, minPoints: number, maxPoints: number) {
    return this.http.post<Assessment>('/api/assessments', {
      subjectId,
      type: 'EXAM',
      minPoints,
      maxPoints,
    });
  }

  saveRegisteredExamPoints(
    examId: number,
    registrationId: number,
    assessmentId: number,
    points: number,
  ) {
    return this.http.put<ExamAttemptRow>(`/api/exam-attempts/exam/${examId}/points`, {
      registrationId,
      assessmentId,
      points,
    });
  }

  saveCourseworkBulk(
    subjectId: number,
    changes: { studentId: number; assessmentId: number; points: number }[],
  ) {
    return this.http.post<void>('/api/student-assessments/bulk', { subjectId, changes });
  }

  publishSitting(examId: number, subjectName: string) {
    return this.http.put<void>(`/api/grades/exam/${examId}/publish`, { subjectName });
  }

  getStudentPublishedGrades(studentId: number) {
    return this.http.get<PublishedGrade[]>(`/api/grades/students/${studentId}`);
  }
}
