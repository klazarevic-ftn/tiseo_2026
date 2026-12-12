package com.fin.tiseo.scheduling_service.controller;

import com.fin.tiseo.scheduling_service.entity.Lecture;
import com.fin.tiseo.scheduling_service.service.LectureScheduleService;
import com.fin.tiseo.scheduling_service.service.LectureService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lectures")
@RequiredArgsConstructor
public class LectureController {

    private final LectureService service;
    private final LectureScheduleService scheduler;

    @GetMapping
    public List<Lecture> findByRoom(
            @RequestParam("roomId") Long roomId,
            @RequestParam("from")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam("to")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to
    ) {
        return service.findByRoom(roomId, from, to);
    }

    @GetMapping("/by-program")
    public List<Lecture> findByProgram(
            @RequestParam("programId") Long programId,
            @RequestParam("studyYear") Integer studyYear,
            @RequestParam("semester") String semester,
            JwtAuthenticationToken authentication
    ) {
        return service.findByProgram(programId, studyYear, semester, authentication.getToken());
    }

    @PostMapping("/generate")
    public LectureScheduleService.ScheduleResult generate(
            @Valid @RequestBody GenerateRequest request,
            JwtAuthenticationToken authentication
    ) {
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Belgrade"));
        int year = today.getYear();
        int academicYear = today.isBefore(LocalDate.of(year, 10, 1)) ? year - 1 : year;
        boolean winter = "WINTER".equals(request.semester());

        LocalDate semesterStart = winter
                ? LocalDate.of(academicYear, 10, 1)
                : LocalDate.of(academicYear + 1, 2, 15);
        LocalDate semesterEnd = winter
                ? LocalDate.of(academicYear + 1, 2, 15)
                : LocalDate.of(academicYear + 1, 6, 1);

        if (!today.isBefore(semesterEnd)) {
            semesterStart = semesterStart.plusYears(1);
            semesterEnd = semesterEnd.plusYears(1);
        }

        LocalDate from = semesterStart.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        LocalDate to = semesterEnd.minusDays(1)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY));

        return scheduler.generate(from, to, request.semester(), authentication.getToken());
    }

    @GetMapping("/me")
    public List<Lecture> findMine(JwtAuthenticationToken authentication) {
        return service.findMine(authentication.getToken());
    }

    public record GenerateRequest(
            @NotNull @Pattern(regexp = "WINTER|SUMMER") String semester
    ) {}
}