package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Exam;
import com.fin.tiseo.scheduling_service.repository.ExamRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.time.LocalDate;
import java.util.Comparator;
import java.time.ZoneId;
import org.springframework.security.oauth2.jwt.Jwt;
import com.fin.tiseo.scheduling_service.repository.ExamRegistrationRepository;

@Service
@RequiredArgsConstructor
public class ExamService {

    private final ExamRepository repository;
    private final CurriculumClient curriculum;
    private final ExamRegistrationRepository registrations;
    private final UserClient users;

    public List<ExamDetails> findForGrading(Long subjectId, Jwt jwt, boolean admin) {
        Long staffId = admin ? null : users.currentStaffId(jwt);
        if (!admin && staffId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return repository.findBySubjectIdOrderByStartTimeDesc(subjectId).stream()
                .filter(exam -> admin || staffId.equals(exam.getTeachingStaffId()))
                .map(this::toDetails)
                .toList();
    }

    public List<RegisteredStudent> findRegisteredStudents(Long examId, Jwt jwt, boolean admin) {
        ExamDetails exam = findById(examId);
        if (!admin) {
            Long staffId = users.currentStaffId(jwt);
            if (staffId == null || !staffId.equals(exam.teachingStaffId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
        }

        return registrations.findByExam_IdAndRefundTransactionIdIsNull(examId).stream()
                .map(registration -> new RegisteredStudent(
                        registration.getId(),
                        registration.getStudentId(),
                        registration.getChargeTransactionId()))
                .toList();
    }

    private ExamDetails toDetails(Exam exam) {
        return new ExamDetails(
                exam.getId(), exam.getSubjectId(), exam.getStartTime(), exam.getTeachingStaffId());
    }

    public record RegisteredStudent(Long registrationId, Long studentId, Long chargeTransactionId) {}

    public ExamDetails findById(Long id) {
        Exam exam = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Ispit nije pronađen."));

        return new ExamDetails(
                exam.getId(),
                exam.getSubjectId(),
                exam.getStartTime(),
                exam.getTeachingStaffId());
    }

    public List<Exam> findByRoom(
            Long roomId, LocalDateTime from, LocalDateTime to
    ) {
        return repository.findByRoom_IdAndStartTimeBetweenOrderByStartTime(
                roomId, from, to);
    }

    public List<Exam> findByDateRange(LocalDate from, LocalDate to) {
        return repository.findByStartTimeLessThanAndEndTimeGreaterThan(
                        to.plusDays(1).atStartOfDay(), from.atStartOfDay())
                .stream()
                .sorted(Comparator.comparing(Exam::getStartTime))
                .toList();
    }

    public List<Exam> findMine(Jwt jwt) {
        return findUpcoming(curriculum.findMyUnpassedSubjects(jwt));
    }

    public List<Exam> findForStudent(Long studentId, Jwt jwt) {
        return findUpcoming(curriculum.findUnpassedSubjects(studentId, jwt));
    }

    private List<Exam> findUpcoming(List<CurriculumClient.Subject> subjects) {
        List<Long> subjectIds = subjects.stream()
                .map(CurriculumClient.Subject::id)
                .toList();

        if (subjectIds.isEmpty()) {
            return List.of();
        }

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Europe/Belgrade"));
        return repository.findBySubjectIdInAndStartTimeAfterOrderByStartTimeAsc(subjectIds, now);
    }

    public record ExamDetails(
            Long id,
            Long subjectId,
            LocalDateTime startTime,
            Long teachingStaffId
    ) {}
}