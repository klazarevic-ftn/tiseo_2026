package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Exam;
import com.fin.tiseo.scheduling_service.repository.ExamRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.time.LocalDate;
import java.util.Comparator;
import java.time.ZoneId;
import org.springframework.security.oauth2.jwt.Jwt;

@Service
@RequiredArgsConstructor
public class ExamService {

    private final ExamRepository repository;
    private final CurriculumClient curriculum;

    public ExamDetails findById(Long id) {
        Exam exam = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Ispit nije pronađen."));

        return new ExamDetails(
                exam.getId(),
                exam.getSubjectId(),
                exam.getStartTime(),
                exam.getTeachingStaffId());
    }

    public List<Exam> findByRoom(
            Long roomId, LocalDateTime from, LocalDateTime to
    ) {
        return repository.findByRoom_IdAndStartTimeBetweenOrderByStartTime(
                roomId, from, to);
    }

    public List<Exam> findByDateRange(LocalDate from, LocalDate to) {
        return repository.findByStartTimeLessThanAndEndTimeGreaterThan(
                        to.plusDays(1).atStartOfDay(), from.atStartOfDay())
                .stream()
                .sorted(Comparator.comparing(Exam::getStartTime))
                .toList();
    }

    public List<Exam> findMine(Jwt jwt) {
        List<Long> subjectIds = curriculum.findMyUnpassedSubjects(jwt).stream()
                .map(CurriculumClient.Subject::id)
                .toList();

        if (subjectIds.isEmpty()) {
            return List.of();
        }

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Europe/Belgrade"));
        return repository.findBySubjectIdInAndStartTimeAfterOrderByStartTimeAsc(
                subjectIds, now);
    }

    public record ExamDetails(
            Long id,
            Long subjectId,
            LocalDateTime startTime,
            Long teachingStaffId
    ) {}
}