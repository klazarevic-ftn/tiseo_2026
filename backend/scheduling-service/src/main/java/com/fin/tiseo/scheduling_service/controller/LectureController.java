package com.fin.tiseo.scheduling_service.controller;

import com.fin.tiseo.scheduling_service.entity.Lecture;
import com.fin.tiseo.scheduling_service.service.LectureService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import com.fin.tiseo.scheduling_service.service.LectureScheduleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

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

    @PostMapping("/generate")
    public LectureScheduleService.ScheduleResult generate(
            @Valid @RequestBody GenerateRequest request,
            JwtAuthenticationToken authentication
    ) {
        if (request.to().isBefore(request.from())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Krajnji datum mora biti na ili posle početnog.");
        }

        return scheduler.generate(
                request.from(), request.to(), request.semester(), authentication.getToken());
    }

    public record GenerateRequest(
            @NotNull LocalDate from,
            @NotNull LocalDate to,
            @NotNull @Pattern(regexp = "WINTER|SUMMER") String semester
    ) {}
}