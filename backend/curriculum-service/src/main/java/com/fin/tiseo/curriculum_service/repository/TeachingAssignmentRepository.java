package com.fin.tiseo.curriculum_service.repository;

import com.fin.tiseo.curriculum_service.entity.TeachingAssignment;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeachingAssignmentRepository extends JpaRepository<TeachingAssignment, Long> {

    @EntityGraph(attributePaths = {"subject", "subject.studyProgram"})
    List<TeachingAssignment> findBySubjectId(Long subjectId);

    @EntityGraph(attributePaths = {"subject", "subject.studyProgram"})
    List<TeachingAssignment> findByTeachingStaffId(Long teachingStaffId);

    boolean existsBySubjectIdAndTeachingStaffId(Long subjectId, Long teachingStaffId);
}