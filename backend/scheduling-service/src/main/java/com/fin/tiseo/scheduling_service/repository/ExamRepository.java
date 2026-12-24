package com.fin.tiseo.scheduling_service.repository;

import com.fin.tiseo.scheduling_service.entity.Exam;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ExamRepository extends JpaRepository<Exam, Long> {

    @EntityGraph(attributePaths = "room")
    List<Exam> findByRoom_IdAndStartTimeBetweenOrderByStartTime(
            Long roomId, LocalDateTime from, LocalDateTime to);

    @EntityGraph(attributePaths = "room")
    List<Exam> findByStartTimeLessThanAndEndTimeGreaterThan(
            LocalDateTime windowEnd, LocalDateTime windowStart);

    @EntityGraph(attributePaths = "room")
    List<Exam> findBySubjectIdInAndStartTimeAfterOrderByStartTimeAsc(
            List<Long> subjectIds, LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Exam> findByIdInOrderByIdAsc(List<Long> examIds);

    List<Exam> findBySubjectIdOrderByStartTimeDesc(Long subjectId);
}