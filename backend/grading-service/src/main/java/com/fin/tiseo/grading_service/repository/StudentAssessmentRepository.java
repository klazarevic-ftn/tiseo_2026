package com.fin.tiseo.grading_service.repository;

import com.fin.tiseo.grading_service.entity.StudentAssessment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;

public interface StudentAssessmentRepository
        extends JpaRepository<StudentAssessment, Long> {

    @EntityGraph(attributePaths = "assessment")
    List<StudentAssessment> findByStudentIdAndAssessment_SubjectId(
            Long studentId, Long subjectId);

    Optional<StudentAssessment> findByStudentIdAndAssessment_Id(
            Long studentId, Long assessmentId);

    @EntityGraph(attributePaths = "assessment")
    List<StudentAssessment> findByAssessment_Id(Long assessmentId);
}