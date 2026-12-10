package com.fin.tiseo.grading_service.service;

import com.fin.tiseo.grading_service.entity.Assessment;
import com.fin.tiseo.grading_service.entity.AssessmentType;
import com.fin.tiseo.grading_service.repository.AssessmentRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.fin.tiseo.grading_service.entity.AssessmentType;

@Service
@RequiredArgsConstructor
public class AssessmentService {

    private final AssessmentRepository repository;

    public List<Assessment> findBySubjectId(Long subjectId) {
        return repository.findBySubjectId(subjectId);
    }

    public Assessment create(
            Long subjectId, AssessmentType type, Integer maxPoints, Integer minPoints
    ) {
        Assessment assessment = new Assessment();
        assessment.setSubjectId(subjectId);
        assessment.setType(type);
        assessment.setMinPoints(type == AssessmentType.EXAM ? minPoints : 0);
        assessment.setMaxPoints(maxPoints);
        return repository.save(assessment);
    }
}