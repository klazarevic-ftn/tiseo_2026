package com.fin.tiseo.grading_service.controller;

import com.fin.tiseo.grading_service.service.CurriculumClient;
import com.fin.tiseo.grading_service.service.ExamAttemptService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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

        service.recordPoints(request.subjectId(), attemptId, request.points());
    }

    public record ExamPointsRequest(
            @NotNull Long subjectId,
            @NotNull Integer points
    ) {}
}