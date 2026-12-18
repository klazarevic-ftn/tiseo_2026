package com.fin.tiseo.scheduling_service.repository;

import com.fin.tiseo.scheduling_service.entity.Exam;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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
}