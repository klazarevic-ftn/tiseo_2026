package com.fin.tiseo.curriculum_service.repository;

import com.fin.tiseo.curriculum_service.entity.Enrollment;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    @EntityGraph(attributePaths = "studyProgram")
    List<Enrollment> findByStudentId(Long studentId);

    @EntityGraph(attributePaths = "studyProgram")
    List<Enrollment> findByStudentIdIn(List<Long> studentIds);

    @EntityGraph(attributePaths = "studyProgram")
    List<Enrollment> findByStudyProgramId(Long studyProgramId);
}