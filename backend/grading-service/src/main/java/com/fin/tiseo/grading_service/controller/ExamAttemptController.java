package com.fin.tiseo.grading_service.controller;

import com.fin.tiseo.grading_service.service.CurriculumClient;
import com.fin.tiseo.grading_service.service.ExamAttemptService;
import com.fin.tiseo.grading_service.service.ExamAttemptService.AttemptRow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/exam-attempts")
@RequiredArgsConstructor
public class ExamAttemptController {

    private final ExamAttemptService service;
    private final CurriculumClient curriculum;

    @GetMapping("/exam/{examId}")
    public List<AttemptRow> findForExam(
            @PathVariable("examId") Long examId,
            JwtAuthenticationToken authentication
    ) {
        return service.findForExam(examId, authentication.getToken());
    }

    @PutMapping("/exam/{examId}/points")
    public AttemptRow saveForRegistration(
            @PathVariable("examId") Long examId,
            @Valid @RequestBody RegistrationPointsRequest request,
            JwtAuthenticationToken authentication
    ) {
        return service.saveForRegistration(
                examId, request.registrationId(), request.assessmentId(),
                request.points(), authentication.getToken());
    }

    @PutMapping("/{attemptId}/points")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recordPoints(
            @PathVariable("attemptId") Long attemptId,
            @Valid @RequestBody ExamPointsRequest request,
            JwtAuthenticationToken authentication
    ) {
        boolean administrator = authentication.getAuthorities()
                .contains(new SimpleGrantedAuthority("ROLE_ADMINISTRATOR"));

        if (!administrator
                && !curriculum.teachesSubject(request.subjectId(), authentication.getToken())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        service.recordPoints(
                request.subjectId(), attemptId, request.points(), authentication.getToken());
    }

    public record RegistrationPointsRequest(
            @NotNull @Positive Long registrationId,
            @NotNull @Positive Long assessmentId,
            @NotNull @PositiveOrZero Integer points
    ) {}

    public record ExamPointsRequest(
            @NotNull Long subjectId,
            @NotNull @PositiveOrZero Integer points
    ) {}
}