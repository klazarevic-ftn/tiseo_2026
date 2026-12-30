package com.fin.tiseo.curriculum_service.repository;

import com.fin.tiseo.curriculum_service.entity.Subject;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    @Override
    @EntityGraph(attributePaths = "studyProgram")
    Optional<Subject> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Subject> findForUpdateById(Long id);

    @EntityGraph(attributePaths = "studyProgram")
    List<Subject> findByStudyProgramId(Long studyProgramId);

    List<Subject> findByStudyProgramIdAndStudyYear(Long studyProgramId, Integer studyYear);
}