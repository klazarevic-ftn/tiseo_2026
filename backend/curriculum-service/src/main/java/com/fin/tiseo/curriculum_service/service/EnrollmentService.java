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
import com.fin.tiseo.curriculum_service.entity.Subject;
import com.fin.tiseo.curriculum_service.repository.SubjectRepository;
import com.fin.tiseo.curriculum_service.repository.TeachingAssignmentRepository;
import java.time.ZoneId;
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
            Long subjectId, int academicYear, Jwt jwt, boolean administrator
    ) {
        if (!administrator) {
            Long staffId = users.currentStaffId(jwt);
            if (staffId == null
                    || !assignments.existsBySubjectIdAndTeachingStaffId(subjectId, staffId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
        }

        Subject subject = subjects.findById(subjectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Predmet nije pronađen."));

        int generation = academicYear - subject.getStudyYear() + 1;
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Belgrade"));

        return repository.findByStudyProgramId(subject.getStudyProgram().getId())
                .stream()
                .filter(enrollment -> enrollment.getStartDate().getYear() == generation)
                .filter(enrollment -> !enrollment.getStartDate().isAfter(today))
                .filter(enrollment -> enrollment.getEndDate() == null
                        || !enrollment.getEndDate().isBefore(today))
                .map(Enrollment::getStudentId)
                .distinct()
                .toList();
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