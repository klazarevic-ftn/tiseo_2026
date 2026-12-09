package com.fin.tiseo.curriculum_service.repository;

import com.fin.tiseo.curriculum_service.entity.SubjectEnrollment;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectEnrollmentRepository extends JpaRepository<SubjectEnrollment, Long> {

    List<SubjectEnrollment> findBySubjectId(Long subjectId);

    @EntityGraph(attributePaths = {"subject", "subject.studyProgram"})
    List<SubjectEnrollment> findByStudentId(Long studentId);
}