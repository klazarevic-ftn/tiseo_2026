package com.fin.tiseo.grading_service.repository;

import com.fin.tiseo.grading_service.entity.Assessment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentRepository extends JpaRepository<Assessment, Long> {

    List<Assessment> findBySubjectId(Long subjectId);
}