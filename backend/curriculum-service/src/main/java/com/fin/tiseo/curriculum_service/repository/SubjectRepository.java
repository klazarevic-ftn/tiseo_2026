package com.fin.tiseo.curriculum_service.repository;

import com.fin.tiseo.curriculum_service.entity.Subject;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    @Override
    @EntityGraph(attributePaths = "studyProgram")
    Optional<Subject> findById(Long id);

    @EntityGraph(attributePaths = "studyProgram")
    List<Subject> findByStudyProgramId(Long studyProgramId);

    List<Subject> findByStudyProgramIdAndStudyYear(Long studyProgramId, Integer studyYear);
}