package com.fin.tiseo.scheduling_service.repository;

import com.fin.tiseo.scheduling_service.entity.Lecture;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LectureRepository extends JpaRepository<Lecture, Long> {

    @EntityGraph(attributePaths = "room")
    List<Lecture> findByRoom_IdAndStartTimeBetweenOrderByStartTime(
            Long roomId, LocalDateTime from, LocalDateTime to);

    @EntityGraph(attributePaths = "room")
    List<Lecture> findByStartTimeLessThanAndEndTimeGreaterThan(
            LocalDateTime windowEnd, LocalDateTime windowStart);

    boolean existsBySubjectIdIn(List<Long> subjectIds);

    Optional<Lecture> findFirstBySubjectIdInOrderByStartTimeAsc(List<Long> subjectIds);

    @EntityGraph(attributePaths = "room")
    List<Lecture> findBySubjectIdInAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
            List<Long> subjectIds, LocalDateTime from, LocalDateTime to);
}