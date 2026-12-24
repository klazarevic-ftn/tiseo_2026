package com.fin.tiseo.grading_service.service;

import com.fin.tiseo.grading_service.entity.Assessment;
import com.fin.tiseo.grading_service.entity.AssessmentType;
import com.fin.tiseo.grading_service.entity.ExamAttempt;
import com.fin.tiseo.grading_service.repository.AssessmentRepository;
import com.fin.tiseo.grading_service.repository.ExamAttemptRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ExamAttemptService {

    private final ExamAttemptRepository repository;
    private final AssessmentRepository assessments;
    private final SchedulingClient scheduling;

    @Transactional(readOnly = true)
    public List<AttemptRow> findForExam(Long examId, Jwt jwt) {
        var registrations = scheduling.findRegistrations(examId, jwt);

        Map<Long, ExamAttempt> attempts = repository.findByExamId(examId).stream()
                .collect(Collectors.toMap(ExamAttempt::getTransactionId, attempt -> attempt));

        return registrations.stream()
                .map(registration -> toRow(registration, attempts.get(registration.chargeTransactionId())))
                .toList();
    }

    @Transactional
    public AttemptRow saveForRegistration(
            Long examId, Long registrationId, Long assessmentId, int points, Jwt jwt
    ) {
        var exam = scheduling.findExam(examId, jwt);
        var registration = scheduling.findRegistrations(examId, jwt).stream()
                .filter(item -> item.registrationId().equals(registrationId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Aktivna prijava za ovaj ispit nije pronađena."));

        var existing = repository.findByTransactionId(registration.chargeTransactionId());
        ExamAttempt attempt = existing.orElseGet(ExamAttempt::new);

        if (existing.isPresent()) {
            if (!attempt.getAssessment().getId().equals(assessmentId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Za ovo polaganje je već izabrana ispitna obaveza.");
            }
        } else {
            Assessment assessment = assessments.findById(assessmentId)
                    .filter(item -> item.getSubjectId().equals(exam.subjectId()))
                    .filter(item -> item.getType() == AssessmentType.EXAM)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Ispitna obaveza nije pronađena za ovaj predmet."));

            attempt.setAssessment(assessment);
            attempt.setStudentId(registration.studentId());
            attempt.setExamId(examId);
            attempt.setTransactionId(registration.chargeTransactionId());
        }

        setPoints(attempt, points);
        return toRow(registration, repository.save(attempt));
    }

    @Transactional
    public void recordPoints(Long subjectId, Long attemptId, int points, Jwt jwt) {
        ExamAttempt attempt = repository.findById(attemptId)
                .filter(item -> item.getAssessment().getSubjectId().equals(subjectId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Polaganje ispita nije pronađeno."));

        boolean registered = scheduling.findRegistrations(attempt.getExamId(), jwt).stream()
                .anyMatch(item -> item.studentId().equals(attempt.getStudentId())
                        && item.chargeTransactionId().equals(attempt.getTransactionId()));
        if (!registered) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Aktivna prijava za ovaj ispit nije pronađena.");
        }

        setPoints(attempt, points);
    }

    private void setPoints(ExamAttempt attempt, int points) {
        if (points < 0 || points > attempt.getAssessment().getMaxPoints()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Broj poena je van dozvoljenog opsega.");
        }

        attempt.setPoints(points);
        attempt.setGraded(true);
    }

    private AttemptRow toRow(SchedulingClient.RegisteredStudent registration, ExamAttempt attempt) {
        return new AttemptRow(
                registration.registrationId(),
                registration.studentId(),
                attempt == null ? null : attempt.getId(),
                attempt == null ? null : attempt.getAssessment().getId(),
                attempt == null || !attempt.isGraded() ? null : attempt.getPoints());
    }

    public record AttemptRow(
            Long registrationId, Long studentId, Long attemptId, Long assessmentId, Integer points
    ) {}
}