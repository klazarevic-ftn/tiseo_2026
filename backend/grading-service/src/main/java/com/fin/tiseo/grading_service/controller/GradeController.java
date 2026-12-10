package com.fin.tiseo.grading_service.controller;

import com.fin.tiseo.grading_service.entity.Grade;
import com.fin.tiseo.grading_service.service.CurriculumClient;
import com.fin.tiseo.grading_service.service.GradeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api/grades")
@RequiredArgsConstructor
public class GradeController {

    private final GradeService service;
    private final CurriculumClient curriculum;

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

        if (!administrator
                && !curriculum.teachesSubject(request.subjectId(), authentication.getToken())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return service.publish(request.subjectId(), attemptId, request.subjectName());
    }

    public record PublishRequest(
            @NotNull Long subjectId,
            @NotBlank String subjectName
    ) {}
}