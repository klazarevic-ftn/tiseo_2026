package com.fin.tiseo.grading_service.service;

import com.fin.tiseo.grading_service.entity.AssessmentType;
import com.fin.tiseo.grading_service.entity.ExamAttempt;
import com.fin.tiseo.grading_service.entity.Grade;
import com.fin.tiseo.grading_service.entity.StudentAssessment;
import com.fin.tiseo.grading_service.repository.ExamAttemptRepository;
import com.fin.tiseo.grading_service.repository.GradeRepository;
import com.fin.tiseo.grading_service.repository.StudentAssessmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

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
    public Grade publish(
            Long subjectId, Long attemptId, String subjectName,
            Jwt jwt, boolean administrator
    ) {
        ExamAttempt attempt = examAttempts.findById(attemptId)
                .filter(item -> item.getAssessment().getSubjectId().equals(subjectId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Polaganje ispita nije pronađeno."));

        SchedulingClient.ExamDetails exam = scheduling.findExam(attempt.getExamId(), jwt);

        if (exam == null || !subjectId.equals(exam.subjectId())
                || exam.teachingStaffId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Ispit nema ispravne podatke o predmetu ili profesoru.");
        }

        String professorName = users.findProfessorName(
                exam.teachingStaffId(), jwt, administrator);

        if (!attempt.isGraded()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Prvo unesite poene sa ispita.");
        }

        Long studentId = attempt.getStudentId();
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
}