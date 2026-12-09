package com.fin.tiseo.curriculum_service.service;

import com.fin.tiseo.curriculum_service.entity.Enrollment;
import com.fin.tiseo.curriculum_service.entity.StudyProgram;
import com.fin.tiseo.curriculum_service.repository.EnrollmentRepository;
import com.fin.tiseo.curriculum_service.repository.StudyProgramRepository;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.fin.tiseo.curriculum_service.repository.SubjectRepository;
import com.fin.tiseo.curriculum_service.repository.TeachingAssignmentRepository;
import org.springframework.security.oauth2.jwt.Jwt;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EnrollmentService {

    private final EnrollmentRepository repository;
    private final StudyProgramRepository studyPrograms;

    private final SubjectRepository subjects;
    private final TeachingAssignmentRepository assignments;
    private final UserClient users;
    private final SubjectEnrollmentService subjectEnrollments;

    public List<Enrollment> findByStudentId(Long studentId) {
        return repository.findByStudentId(studentId);
    }

    public List<Enrollment> findMine(Jwt jwt) {
        List<Long> studentIds = users.currentStudentIds(jwt);
        return studentIds.isEmpty() ? List.of() : repository.findByStudentIdIn(studentIds);
    }

    public List<Enrollment> findByStudyProgramId(Long studyProgramId) {
        return repository.findByStudyProgramId(studyProgramId);
    }

    public List<Long> findStudentIdsForSubject(
            Long subjectId, Jwt jwt, boolean administrator
    ) {
        if (!administrator) {
            Long staffId = users.currentStaffId(jwt);
            if (staffId == null
                    || !assignments.existsBySubjectIdAndTeachingStaffId(subjectId, staffId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
        }

        if (!subjects.existsById(subjectId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Predmet nije pronađen.");
        }

        return subjectEnrollments.findStudentIds(subjectId);
    }

    public List<UserClient.StudentSummary> findStudentsForSubject(
            Long subjectId, Jwt jwt, boolean administrator
    ) {
        if (!administrator) {
            Long staffId = users.currentStaffId(jwt);
            if (staffId == null
                    || !assignments.existsBySubjectIdAndTeachingStaffId(subjectId, staffId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
        }

        if (!subjects.existsById(subjectId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Predmet nije pronađen.");
        }

        List<Long> studentIds = subjectEnrollments.findStudentIds(subjectId);
        return users.findStudentSummaries(studentIds, jwt);
    }

    @Transactional
    public Enrollment create(Long studentId, Long studyProgramId,
                             LocalDate startDate, LocalDate endDate) {
        return save(new Enrollment(), studentId, studyProgramId, startDate, endDate);
    }

    @Transactional
    public Enrollment update(Long id, Long studentId, Long studyProgramId,
                             LocalDate startDate, LocalDate endDate) {
        Enrollment enrollment = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Upis nije pronađen."));
        return save(enrollment, studentId, studyProgramId, startDate, endDate);
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    private Enrollment save(Enrollment enrollment, Long studentId, Long studyProgramId,
                            LocalDate startDate, LocalDate endDate) {
        StudyProgram program = studyPrograms.findById(studyProgramId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Studijski program nije pronađen."));

        enrollment.setStudentId(studentId);
        enrollment.setStudyProgram(program);
        enrollment.setStartDate(startDate);
        enrollment.setEndDate(endDate);
        return repository.save(enrollment);
    }
}