package com.fin.tiseo.grading_service.service;

import com.fin.tiseo.grading_service.entity.AssessmentType;
import com.fin.tiseo.grading_service.entity.ExamAttempt;
import com.fin.tiseo.grading_service.entity.Grade;
import com.fin.tiseo.grading_service.entity.StudentAssessment;
import com.fin.tiseo.grading_service.repository.ExamAttemptRepository;
import com.fin.tiseo.grading_service.repository.GradeRepository;
import com.fin.tiseo.grading_service.repository.StudentAssessmentRepository;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class GradeService {

    private final GradeRepository repository;
    private final ExamAttemptRepository examAttempts;
    private final StudentAssessmentRepository studentAssessments;
    private final UserClient users;
    private final SchedulingClient scheduling;

    public List<Grade> findMyPassedGrades(Jwt jwt) {
        return repository.findByStudentIdInAndValueGreaterThanEqual(
                users.currentStudentIds(jwt), 6);
    }

    @Transactional
    public Grade publish(Long subjectId, Long attemptId, String subjectName,
                         Jwt jwt, boolean administrator) {
        ExamAttempt attempt = examAttempts.findById(attemptId)
                .filter(item -> subjectId.equals(item.getAssessment().getSubjectId()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Polaganje ispita nije pronađeno."));

        var exam = findExam(attempt.getExamId(), jwt);
        if (!subjectId.equals(exam.subjectId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Ispit ne pripada ovom predmetu.");
        }

        boolean registered = scheduling.findRegistrations(exam.id(), jwt).stream()
                .anyMatch(item -> item.studentId().equals(attempt.getStudentId())
                        && item.chargeTransactionId().equals(attempt.getTransactionId()));

        if (!registered || !attempt.isGraded()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Za objavu su potrebni aktivna prijava i sačuvani poeni.");
        }

        String professorName = users.findProfessorName(exam.teachingStaffId(), jwt, administrator);
        return saveGrade(attempt, exam, subjectName, professorName);
    }

    @Transactional
    public void publishSitting(Long examId, String subjectName, Jwt jwt, boolean administrator) {
        var exam = findExam(examId, jwt);
        var registrations = scheduling.findRegistrations(examId, jwt);

        if (registrations.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nema prijavljenih studenata za ovaj termin.");
        }

        var attemptsByCharge = examAttempts.findByExamId(examId).stream()
                .collect(Collectors.toMap(ExamAttempt::getTransactionId, attempt -> attempt));

        var attempts = registrations.stream().map(registration -> {
            ExamAttempt attempt = attemptsByCharge.get(registration.chargeTransactionId());
            if (attempt == null || !attempt.isGraded()
                    || !registration.studentId().equals(attempt.getStudentId())
                    || !exam.subjectId().equals(attempt.getAssessment().getSubjectId())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Sačuvajte poene za sve prijavljene studente.");
            }
            return attempt;
        }).toList();

        String professorName = users.findProfessorName(exam.teachingStaffId(), jwt, administrator);
        for (ExamAttempt attempt : attempts) {
            saveGrade(attempt, exam, subjectName, professorName);
        }
    }

    private SchedulingClient.ExamDetails findExam(Long examId, Jwt jwt) {
        var exam = scheduling.findExam(examId, jwt);
        if (exam == null || exam.teachingStaffId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Ispit nema ispravne podatke o profesoru.");
        }
        return exam;
    }

    private Grade saveGrade(ExamAttempt attempt, SchedulingClient.ExamDetails exam,
                            String subjectName, String professorName) {
        Long studentId = attempt.getStudentId();
        Long subjectId = exam.subjectId();

        int courseworkPoints = studentAssessments
                .findByStudentIdAndAssessment_SubjectId(studentId, subjectId)
                .stream()
                .filter(result -> result.getAssessment().getType() != AssessmentType.EXAM)
                .mapToInt(StudentAssessment::getPoints)
                .sum();

        int total = courseworkPoints + attempt.getPoints();
        int value = 5;
        if (total >= 51 && attempt.getPoints() >= attempt.getAssessment().getMinPoints()) {
            value = Math.min(10, 1 + (total - 1) / 10);
        }

        Grade grade = repository.findByStudentIdAndSubjectId(studentId, subjectId)
                .orElseGet(Grade::new);
        grade.setStudentId(studentId);
        grade.setSubjectId(subjectId);
        grade.setSubjectName(subjectName);
        grade.setValue(value);
        grade.setPassedOn(value >= 6 ? exam.startTime().toLocalDate() : null);
        grade.setProfessorName(professorName);

        return repository.save(grade);
    }

    public List<Grade> findPassedGrades(Long studentId) {
        return repository.findByStudentIdInAndValueGreaterThanEqual(List.of(studentId), 6);
    }

    public List<Grade> findPublishedGrades(Long studentId) {
        return repository.findByStudentIdOrderBySubjectNameAsc(studentId);
    }
}