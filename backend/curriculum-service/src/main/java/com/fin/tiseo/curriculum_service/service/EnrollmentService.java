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
import com.fin.tiseo.curriculum_service.entity.Subject;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Isolation;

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

    private final GradeClient grades;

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
    public Enrollment create(
            Long studentId, Long studyProgramId,
            LocalDate startDate, LocalDate endDate
    ) {
        Enrollment enrollment = save(
                new Enrollment(), studentId, studyProgramId, startDate, endDate);

        subjectEnrollments.enrollInYear(studentId, studyProgramId, enrollment.getCurrentYear());
        return enrollment;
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

    public AdvancementStatus getAdvancementStatus(Long studentId, Jwt jwt) {
        LocalDate today = LocalDate.now();
        return advancementStatus(findActiveEnrollment(studentId, today), today, jwt);
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void advance(Long studentId, int targetYear, Jwt jwt) {
        LocalDate today = LocalDate.now();
        Enrollment enrollment = findActiveEnrollment(studentId, today);

        if (targetYear != enrollment.getCurrentYear() + 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Može se upisati samo naredna godina studija.");
        }

        AdvancementStatus status = advancementStatus(enrollment, today, jwt);
        if (status.blockedReason() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, status.blockedReason());
        }

        subjectEnrollments.enrollInYear(
                studentId, enrollment.getStudyProgram().getId(), targetYear);
        enrollment.setCurrentYear(targetYear);
    }

    private Enrollment findActiveEnrollment(Long studentId, LocalDate today) {
        return repository.findByStudentId(studentId).stream()
                .filter(enrollment -> !enrollment.getStartDate().isAfter(today))
                .filter(enrollment -> enrollment.getEndDate() == null
                        || !enrollment.getEndDate().isBefore(today))
                .max(Comparator.comparing(Enrollment::getStartDate).thenComparing(Enrollment::getId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Student nema aktivan upis."));
    }

    private AdvancementStatus advancementStatus(Enrollment enrollment, LocalDate today, Jwt jwt) {
        Long studentId = enrollment.getStudentId();
        StudyProgram program = enrollment.getStudyProgram();
        int currentYear = enrollment.getCurrentYear();
        int requiredTotalEcts = currentYear * 36;

        LocalDate october = LocalDate.of(today.getYear(), 10, 1);
        LocalDate academicYearStart = today.isBefore(october) ? october.minusYears(1) : october;

        List<GradeClient.PassedGrade> passed = grades.findPassedGrades(studentId, jwt).stream()
                .filter(grade -> grade.passedOn() == null || !grade.passedOn().isAfter(today))
                .toList();

        Set<Long> passedSubjectIds = passed.stream()
                .map(GradeClient.PassedGrade::subjectId)
                .collect(Collectors.toSet());

        Set<Long> passedThisYear = passed.stream()
                .filter(grade -> grade.passedOn() != null
                        && !grade.passedOn().isBefore(academicYearStart))
                .map(GradeClient.PassedGrade::subjectId)
                .collect(Collectors.toSet());

        List<Subject> enrolledSubjects = subjectEnrollments.findSubjects(studentId).stream()
                .filter(subject -> program.getId().equals(subject.getStudyProgram().getId()))
                .toList();

        int totalEcts = enrolledSubjects.stream()
                .filter(subject -> passedSubjectIds.contains(subject.getId()))
                .mapToInt(Subject::getEcts)
                .sum();

        int academicYearEcts = enrolledSubjects.stream()
                .filter(subject -> passedThisYear.contains(subject.getId()))
                .mapToInt(Subject::getEcts)
                .sum();

        String blockedReason = null;
        if (currentYear >= program.getNoOfSemesters() / 2) {
            blockedReason = "Student je na završnoj godini.";
        } else if (academicYearEcts < 36 && totalEcts < requiredTotalEcts) {
            blockedReason = "Student nema dovoljno ESPB za upis naredne godine.";
        } else if (subjects.findByStudyProgramIdAndStudyYear(program.getId(), currentYear + 1).isEmpty()) {
            blockedReason = "Naredna godina nema definisane predmete.";
        }

        return new AdvancementStatus(
                currentYear, academicYearEcts, totalEcts, requiredTotalEcts, blockedReason);
    }

    public record AdvancementStatus(
            int currentYear,
            int academicYearEcts,
            int totalEcts,
            int requiredTotalEcts,
            String blockedReason
    ) {}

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