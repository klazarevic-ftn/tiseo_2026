package com.fin.tiseo.grading_service.controller;

import com.fin.tiseo.grading_service.entity.StudentAssessment;
import com.fin.tiseo.grading_service.service.CurriculumClient;
import com.fin.tiseo.grading_service.service.StudentAssessmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.fin.tiseo.grading_service.service.StudentAssessmentService.ScoreUpdate;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

@RestController
@RequestMapping("/api/student-assessments")
@RequiredArgsConstructor
public class StudentAssessmentController {

    private final StudentAssessmentService service;
    private final CurriculumClient curriculum;

    @GetMapping(params = {"studentId", "!assessmentId"})
    public List<StudentAssessment> findByStudentAndSubject(
            @RequestParam("studentId") Long studentId,
            @RequestParam("subjectId") Long subjectId,
            JwtAuthenticationToken authentication
    ) {
        checkAccess(subjectId, authentication);
        return service.findByStudentAndSubject(studentId, subjectId);
    }

    @GetMapping(params = {"assessmentId", "!studentId"})
    public List<StudentAssessment> findByAssessment(
            @RequestParam("subjectId") Long subjectId,
            @RequestParam("assessmentId") Long assessmentId,
            JwtAuthenticationToken authentication
    ) {
        checkAccess(subjectId, authentication);
        return service.findByAssessment(subjectId, assessmentId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StudentAssessment create(
            @Valid @RequestBody PointsRequest request,
            JwtAuthenticationToken authentication
    ) {
        checkAccess(request.subjectId(), authentication);
        return service.create(
                request.studentId(), request.subjectId(),
                request.assessmentId(), request.points());
    }

    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveBulk(
            @Valid @RequestBody BulkPointsRequest request,
            JwtAuthenticationToken authentication
    ) {
        checkAccess(request.subjectId(), authentication);

        Set<Long> studentIds = curriculum.findStudentIdsForSubject(
                request.subjectId(), authentication.getToken());

        if (request.changes().stream().anyMatch(change -> !studentIds.contains(change.studentId()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Neki od izabranih studenata nisu upisani na predmet.");
        }

        service.saveBulk(request.subjectId(), request.changes());
    }

    private void checkAccess(Long subjectId, JwtAuthenticationToken authentication) {
        boolean administrator = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMINISTRATOR"));

        if (!administrator && !curriculum.teachesSubject(subjectId, authentication.getToken())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    public record BulkPointsRequest(
            @NotNull @Positive Long subjectId,
            @NotEmpty List<@NotNull @Valid ScoreUpdate> changes
    ) {}

    public record PointsRequest(
            @NotNull @Positive Long studentId,
            @NotNull @Positive Long subjectId,
            @NotNull @Positive Long assessmentId,
            @NotNull @PositiveOrZero Integer points
    ) {}
}