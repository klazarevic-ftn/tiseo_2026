package com.fin.tiseo.curriculum_service.service;

import com.fin.tiseo.curriculum_service.entity.Subject;
import com.fin.tiseo.curriculum_service.entity.SubjectEnrollment;
import com.fin.tiseo.curriculum_service.repository.SubjectEnrollmentRepository;
import com.fin.tiseo.curriculum_service.repository.SubjectRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;
import org.springframework.security.oauth2.jwt.Jwt;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubjectEnrollmentService {

    private final SubjectEnrollmentRepository repository;
    private final SubjectRepository subjects;
    private final UserClient users;
    private final GradeClient grades;

    public List<Long> findStudentIds(Long subjectId) {
        return repository.findBySubjectId(subjectId).stream()
                .map(SubjectEnrollment::getStudentId)
                .toList();
    }

    public List<Subject> findSubjects(Long studentId) {
        return repository.findByStudentId(studentId).stream()
                .map(SubjectEnrollment::getSubject)
                .toList();
    }

    @Transactional
    public void enrollInYear(Long studentId, Long studyProgramId, int studyYear) {
        List<Long> enrolledSubjectIds = findSubjects(studentId).stream()
                .map(Subject::getId)
                .toList();

        for (Subject subject : subjects.findByStudyProgramIdAndStudyYear(studyProgramId, studyYear)) {
            if (!enrolledSubjectIds.contains(subject.getId())) {
                SubjectEnrollment enrollment = new SubjectEnrollment();
                enrollment.setStudentId(studentId);
                enrollment.setSubject(subject);
                repository.save(enrollment);
            }
        }
    }

    public List<Subject> findMyUnpassedSubjects(Jwt jwt) {
        List<GradeClient.PassedGrade> passed = grades.findMyPassedGrades(jwt);

        return users.currentStudentIds(jwt).stream()
                .flatMap(studentId -> unpassedSubjects(studentId, passed).stream())
                .toList();
    }

    public List<Subject> findUnpassedSubjects(Long studentId, Jwt jwt) {
        return unpassedSubjects(studentId, grades.findPassedGrades(studentId, jwt));
    }

    private List<Subject> unpassedSubjects(Long studentId, List<GradeClient.PassedGrade> passed) {
        Set<Long> passedSubjectIds = Set.copyOf(passed.stream()
                .filter(grade -> studentId.equals(grade.studentId()))
                .map(GradeClient.PassedGrade::subjectId)
                .toList());

        return findSubjects(studentId).stream()
                .filter(subject -> !passedSubjectIds.contains(subject.getId()))
                .toList();
    }
}