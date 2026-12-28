package com.fin.tiseo.grading_service.repository;

import com.fin.tiseo.grading_service.entity.Grade;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface GradeRepository extends JpaRepository<Grade, Long> {

    Optional<Grade> findByStudentIdAndSubjectId(Long studentId, Long subjectId);

    List<Grade> findByStudentIdInAndValueGreaterThanEqual(List<Long> studentIds, int minimumGrade);

    List<Grade> findByStudentIdOrderBySubjectNameAsc(Long studentId);
}