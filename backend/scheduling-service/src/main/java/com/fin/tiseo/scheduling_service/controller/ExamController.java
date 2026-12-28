package com.fin.tiseo.scheduling_service.controller;

import com.fin.tiseo.scheduling_service.service.ExamService;
import com.fin.tiseo.scheduling_service.service.ExamService.ExamDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.fin.tiseo.scheduling_service.entity.Exam;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestParam;
import com.fin.tiseo.scheduling_service.service.ExamScheduleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.server.ResponseStatusException;
import com.fin.tiseo.scheduling_service.service.ExamService.RegisteredStudent;

@RestController
@RequestMapping("/api/exams")
@RequiredArgsConstructor
public class ExamController {

    private final ExamService service;
    private final ExamScheduleService scheduler;

    @GetMapping("/me")
    public List<Exam> findMine(JwtAuthenticationToken authentication) {
        return service.findMine(authentication.getToken());
    }

    @GetMapping("/{id}")
    public ExamDetails findById(@PathVariable("id") Long id) {
        return service.findById(id);
    }

    @GetMapping(params = "roomId")
    public List<Exam> findByRoom(
            @RequestParam("roomId") Long roomId,
            @RequestParam("from")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam("to")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to
    ) {
        return service.findByRoom(roomId, from, to);
    }

    @GetMapping(params = "!roomId")
    public List<Exam> findByDateRange(
            @RequestParam("from")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        LocalDate end = to == null ? ExamScheduleService.periodEnd(from) : to;

        if (end.isBefore(from)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Krajnji datum mora biti na ili posle početnog.");
        }

        return service.findByDateRange(from, end);
    }

    @PostMapping("/generate")
    public ExamScheduleService.ScheduleResult generate(
            @Valid @RequestBody GenerateRequest request,
            JwtAuthenticationToken authentication
    ) {
        return scheduler.generate(request.from(), request.semester(), authentication.getToken());
    }

    @GetMapping("/assigned")
    public List<ExamDetails> findForGrading(
            @RequestParam("subjectId") Long subjectId,
            JwtAuthenticationToken authentication
    ) {
        return service.findForGrading(
                subjectId, authentication.getToken(), isAdministrator(authentication));
    }

    @GetMapping("/{examId}/registrations")
    public List<RegisteredStudent> findRegisteredStudents(
            @PathVariable("examId") Long examId,
            JwtAuthenticationToken authentication
    ) {
        return service.findRegisteredStudents(
                examId, authentication.getToken(), isAdministrator(authentication));
    }

    @GetMapping("/students/{studentId}")
    public List<Exam> findForStudent(
            @PathVariable("studentId") Long studentId,
            JwtAuthenticationToken authentication
    ) {
        return service.findForStudent(studentId, authentication.getToken());
    }

    private boolean isAdministrator(JwtAuthenticationToken authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMINISTRATOR"));
    }

    public record GenerateRequest(
            @NotNull LocalDate from,
            @NotNull @Pattern(regexp = "WINTER|SUMMER") String semester
    ) {}
}