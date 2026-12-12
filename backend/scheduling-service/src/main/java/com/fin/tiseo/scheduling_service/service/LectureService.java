package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Lecture;
import com.fin.tiseo.scheduling_service.repository.LectureRepository;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LectureService {

    private final LectureRepository repository;
    private final CurriculumClient curriculum;

    public List<Lecture> findByRoom(
            Long roomId, LocalDateTime from, LocalDateTime to
    ) {
        return repository.findByRoom_IdAndStartTimeBetweenOrderByStartTime(
                roomId, from, to);
    }

    public List<Lecture> findByProgram(
            Long programId, Integer studyYear, String semester, Jwt jwt
    ) {
        List<Long> subjectIds = curriculum.findSubjects(programId, jwt).stream()
                .filter(subject -> studyYear.equals(subject.studyYear()))
                .filter(subject -> semester.equals(subject.semester()))
                .map(CurriculumClient.Subject::id)
                .toList();

        if (subjectIds.isEmpty()) {
            return List.of();
        }

        var firstLecture = repository.findFirstBySubjectIdInOrderByStartTimeAsc(subjectIds);
        if (firstLecture.isEmpty()) {
            return List.of();
        }

        LocalDateTime monday = firstLecture.get().getStartTime().toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay();

        return repository
                .findBySubjectIdInAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
                        subjectIds, monday, monday.plusWeeks(1));
    }
}