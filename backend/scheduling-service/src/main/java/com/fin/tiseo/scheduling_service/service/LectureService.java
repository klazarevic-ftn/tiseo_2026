package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Lecture;
import com.fin.tiseo.scheduling_service.repository.LectureRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LectureService {

    private final LectureRepository repository;
    private final CurriculumClient curriculum;

    public List<Lecture> findByRoom(Long roomId, LocalDateTime from, LocalDateTime to) {
        return repository.findByRoom_IdAndStartTimeBetweenOrderByStartTime(roomId, from, to);
    }

    public List<Lecture> findByProgram(
            Long programId, Integer studyYear, String semester, Jwt jwt
    ) {
        return findProgramWeek(
                curriculum.findSubjects(programId, jwt), studyYear, semester, null);
    }

    public List<Lecture> findMine(Jwt jwt) {
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Belgrade"));
        int academicYear = today.getMonthValue() >= 10 ? today.getYear() : today.getYear() - 1;

        LocalDate summerStart = LocalDate.of(academicYear + 1, 2, 15);
        LocalDate summerEnd = LocalDate.of(academicYear + 1, 6, 1);

        if (!today.isBefore(summerEnd)) {
            return List.of();
        }

        boolean winter = today.isBefore(summerStart);
        String semester = winter ? "WINTER" : "SUMMER";
        LocalDate semesterStart = winter ? LocalDate.of(academicYear, 10, 1) : summerStart;

        LocalDateTime monday = semesterStart
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
                .atStartOfDay();

        return findProgramWeek(curriculum.findMyProgramSubjects(jwt), null, semester, monday);
    }

    private List<Lecture> findProgramWeek(
            List<CurriculumClient.Subject> subjects,
            Integer studyYear,
            String semester,
            LocalDateTime monday
    ) {
        List<Long> subjectIds = subjects.stream()
                .filter(subject -> semester.equals(subject.semester()))
                .filter(subject -> studyYear == null || studyYear.equals(subject.studyYear()))
                .map(CurriculumClient.Subject::id)
                .toList();

        if (subjectIds.isEmpty()) {
            return List.of();
        }

        if (monday == null) {
            var firstLecture = repository.findFirstBySubjectIdInOrderByStartTimeAsc(subjectIds);
            if (firstLecture.isEmpty()) {
                return List.of();
            }

            monday = firstLecture.get().getStartTime().toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .atStartOfDay();
        }

        return repository
                .findBySubjectIdInAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
                        subjectIds, monday, monday.plusWeeks(1));
    }
}