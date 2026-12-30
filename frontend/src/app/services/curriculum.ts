import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { forkJoin, map, of, switchMap } from 'rxjs';

export interface StudyProgramRequest {
  name: string;
  description: string;
  type: 'BACHELOR' | 'MASTER' | 'PHD';
  noOfSemesters: number;
  noOfStudents: number;
  totalECTS: number;
}

export interface StudyProgram extends StudyProgramRequest {
  id: number;
}

export interface SubjectRequest {
  name: string;
  description: string;
  studyYear: number;
  semester: 'WINTER' | 'SUMMER';
  ects: number;
  studyProgramId: number;
}

export interface Subject extends Omit<SubjectRequest, 'studyProgramId'> {
  id: number;
  studyProgram: StudyProgram;
}

export interface TeachingAssignment {
  id: number;
  teachingStaffId: number;
  role: 'PROF' | 'TA' | 'DEMO';
  subject: Subject;
}

export interface StudentSummary {
  id: number;
  index: string;
  firstName: string;
  lastName: string;
}

export interface AdvancementStatus {
  currentYear: number;
  academicYearEcts: number;
  totalEcts: number;
  requiredTotalEcts: number;
  blockedReason: string | null;
}

export interface Enrollment {
  id: number;
  studentId: number;
  startDate: string;
  endDate: string | null;
  studyProgram: { id: number; name: string };
}

@Service()
export class Curriculum {
  private http = inject(HttpClient);

  getMyEnrollments() {
    return this.http.get<Enrollment[]>('/api/enrollments/me');
  }

  getMyProgramSubjects() {
    return this.http.get<Subject[]>('/api/subjects/me/program');
  }

  createEnrollment(studentId: number, studyProgramId: number, startDate: string) {
    return this.http.post<Enrollment>('/api/enrollments', {
      studentId,
      studyProgramId,
      startDate,
    });
  }

  getMyUnpassedSubjects() {
    return this.http.get<Subject[]>('/api/subjects/me/unpassed');
  }

  getMyTeachingAssignments() {
    return this.http.get<TeachingAssignment[]>('/api/teaching-assignments/me');
  }

  getStudentsForSubject(subjectId: number) {
    return this.http.get<StudentSummary[]>(`/api/enrollments/subject/${subjectId}/students`);
  }

  getTeachingAssignments(subjectId: number) {
    return this.http.get<TeachingAssignment[]>('/api/teaching-assignments', {
      params: { subjectId },
    });
  }

  assignTeacher(subjectId: number, teachingStaffId: number, role: TeachingAssignment['role']) {
    return this.http.post<TeachingAssignment>('/api/teaching-assignments', {
      subjectId,
      teachingStaffId,
      role,
    });
  }

  removeTeachingAssignment(id: number) {
    return this.http.delete<void>(`/api/teaching-assignments/${id}`);
  }

  getPrograms() {
    return this.http.get<StudyProgram[]>('/api/study-programs');
  }

  saveProgram(program: StudyProgramRequest, id: number | null) {
    const url = '/api/study-programs';
    return id === null
      ? this.http.post<StudyProgram>(url, program)
      : this.http.put<StudyProgram>(`${url}/${id}`, program);
  }

  getSubjects(studyProgramId: number) {
    return this.http.get<Subject[]>('/api/subjects', {
      params: { studyProgramId },
    });
  }

  saveSubject(subject: SubjectRequest, id: number | null) {
    const url = '/api/subjects';
    return id === null
      ? this.http.post<Subject>(url, subject)
      : this.http.put<Subject>(`${url}/${id}`, subject);
  }

  getTeachingAssignmentsByStaff(teachingStaffId: number) {
    return this.http.get<TeachingAssignment[]>('/api/teaching-assignments', {
      params: { teachingStaffId },
    });
  }

  getStudentUnpassedSubjects(studentId: number) {
    return this.http.get<Subject[]>(`/api/subjects/students/${studentId}/unpassed`);
  }

  getStudentEnrollments(studentId: number) {
    return this.http.get<Enrollment[]>('/api/enrollments', {
      params: { studentId },
    });
  }

  getStudentProgramSubjects(studentId: number) {
    return this.getStudentEnrollments(studentId).pipe(
      switchMap((enrollments) => {
        const programIds = [...new Set(enrollments.map(({ studyProgram }) => studyProgram.id))];

        return programIds.length
          ? forkJoin(programIds.map((id) => this.getSubjects(id))).pipe(
              map((subjects) => subjects.flat()),
            )
          : of<Subject[]>([]);
      }),
    );
  }

  getAdvancementStatus(studentId: number) {
    return this.http.get<AdvancementStatus>(`/api/enrollments/students/${studentId}/advancement`);
  }

  advanceStudent(studentId: number, targetYear: number) {
    return this.http.post<void>(`/api/enrollments/students/${studentId}/advancement`, {
      targetYear,
    });
  }

  replaceLeadProfessor(assignmentId: number, subjectId: number, teachingStaffId: number) {
    return this.http.put<TeachingAssignment>(`/api/teaching-assignments/${assignmentId}`, {
      subjectId,
      teachingStaffId,
      role: 'PROF',
    });
  }
}
