package com.fin.tiseo.grading_service.service;

import com.fin.tiseo.grading_service.entity.Assessment;
import com.fin.tiseo.grading_service.entity.StudentAssessment;
import com.fin.tiseo.grading_service.repository.AssessmentRepository;
import com.fin.tiseo.grading_service.repository.StudentAssessmentRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.fin.tiseo.grading_service.entity.AssessmentType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentAssessmentService {

    private final StudentAssessmentRepository repository;
    private final AssessmentRepository assessments;

    public List<StudentAssessment> findByStudentAndSubject(Long studentId, Long subjectId) {
        return repository.findByStudentIdAndAssessment_SubjectId(studentId, subjectId);
    }

    public StudentAssessment create(
            Long studentId, Long subjectId, Long assessmentId, Integer points
    ) {
        Assessment assessment = findCourseworkAssessment(subjectId, assessmentId);

        if (points > assessment.getMaxPoints()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Broj poena prelazi maksimum za ovu obavezu.");
        }

        StudentAssessment result = repository
                .findByStudentIdAndAssessment_Id(studentId, assessmentId)
                .orElseGet(StudentAssessment::new);
        result.setStudentId(studentId);
        result.setAssessment(assessment);
        result.setPoints(points);
        return repository.save(result);
    }

    public List<StudentAssessment> findByAssessment(Long subjectId, Long assessmentId) {
        Assessment assessment = findCourseworkAssessment(subjectId, assessmentId);
        return repository.findByAssessment_Id(assessment.getId());
    }

    private Assessment findCourseworkAssessment(Long subjectId, Long assessmentId) {
        return assessments.findById(assessmentId)
                .filter(assessment -> assessment.getSubjectId().equals(subjectId))
                .filter(assessment -> assessment.getType() != AssessmentType.EXAM)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Obaveza nije pronađena za ovaj predmet."));
    }

    @Transactional
    public void saveBulk(Long subjectId, List<ScoreUpdate> changes) {
        for (ScoreUpdate change : changes) {
            create(change.studentId(), subjectId, change.assessmentId(), change.points());
        }
    }

    public record ScoreUpdate(
            @NotNull @Positive Long studentId,
            @NotNull @Positive Long assessmentId,
            @NotNull @PositiveOrZero Integer points
    ) {}
}