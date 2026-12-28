package com.fin.tiseo.grading_service.controller;

import com.fin.tiseo.grading_service.entity.Grade;
import com.fin.tiseo.grading_service.service.GradeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/grades")
@RequiredArgsConstructor
public class GradeController {

    private final GradeService service;

    @GetMapping("/me/passed")
    public List<Grade> findMyPassedGrades(JwtAuthenticationToken authentication) {
        return service.findMyPassedGrades(authentication.getToken());
    }

    @PutMapping("/attempts/{attemptId}/publish")
    public Grade publish(
            @PathVariable("attemptId") Long attemptId,
            @Valid @RequestBody PublishRequest request,
            JwtAuthenticationToken authentication
    ) {
        boolean administrator = authentication.getAuthorities()
                .contains(new SimpleGrantedAuthority("ROLE_ADMINISTRATOR"));

        return service.publish(
                request.subjectId(), attemptId, request.subjectName(),
                authentication.getToken(), administrator);
    }

    @PutMapping("/exam/{examId}/publish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publishSitting(
            @PathVariable("examId") Long examId,
            @Valid @RequestBody PublishSittingRequest request,
            JwtAuthenticationToken authentication
    ) {
        boolean administrator = authentication.getAuthorities()
                .contains(new SimpleGrantedAuthority("ROLE_ADMINISTRATOR"));

        service.publishSitting(
                examId, request.subjectName(), authentication.getToken(), administrator);
    }

    @GetMapping("/students/{studentId}/passed")
    public List<Grade> findPassedGrades(@PathVariable("studentId") Long studentId) {
        return service.findPassedGrades(studentId);
    }

    @GetMapping("/students/{studentId}")
    public List<Grade> findPublishedGrades(@PathVariable("studentId") Long studentId) {
        return service.findPublishedGrades(studentId);
    }

    public record PublishSittingRequest(@NotBlank String subjectName) {}

    public record PublishRequest(
            @NotNull Long subjectId,
            @NotBlank String subjectName
    ) {}
}