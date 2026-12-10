package com.fin.tiseo.grading_service.controller;

import com.fin.tiseo.grading_service.entity.Assessment;
import com.fin.tiseo.grading_service.service.AssessmentService;
import com.fin.tiseo.grading_service.service.CurriculumClient;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/assessments")
@RequiredArgsConstructor
public class AssessmentController {

    private final AssessmentService service;
    private final CurriculumClient curriculum;

    @GetMapping
    public List<Assessment> findBySubjectId(
            @RequestParam("subjectId") Long subjectId,
            JwtAuthenticationToken authentication
    ) {
        checkAccess(subjectId, authentication);
        return service.findBySubjectId(subjectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Assessment create(
            @Valid @RequestBody Assessment request,
            JwtAuthenticationToken authentication
    ) {
        checkAccess(request.getSubjectId(), authentication);
        return service.create(
                request.getSubjectId(), request.getType(),
                request.getMaxPoints(), request.getMinPoints());
    }

    private void checkAccess(Long subjectId, JwtAuthenticationToken authentication) {
        boolean administrator = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMINISTRATOR"));

        if (!administrator && !curriculum.teachesSubject(subjectId, authentication.getToken())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}