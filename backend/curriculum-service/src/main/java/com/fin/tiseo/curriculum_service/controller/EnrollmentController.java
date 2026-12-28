package com.fin.tiseo.curriculum_service.controller;

import com.fin.tiseo.curriculum_service.entity.Enrollment;
import com.fin.tiseo.curriculum_service.service.EnrollmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import com.fin.tiseo.curriculum_service.service.UserClient.StudentSummary;

@RestController
@RequestMapping("/api/enrollments")
@RequiredArgsConstructor
public class EnrollmentController {

    private final EnrollmentService service;

    @GetMapping("/me")
    public List<Enrollment> findMine(JwtAuthenticationToken authentication) {
        return service.findMine(authentication.getToken());
    }

    @GetMapping(params = {"studentId", "!studyProgramId"})
    public List<Enrollment> findByStudentId(@RequestParam("studentId") Long studentId) {
        return service.findByStudentId(studentId);
    }

    @GetMapping(params = {"studyProgramId", "!studentId"})
    public List<Enrollment> findByStudyProgramId(
            @RequestParam("studyProgramId") Long studyProgramId
    ) {
        return service.findByStudyProgramId(studyProgramId);
    }

    @GetMapping("/subject/{subjectId}/students")
    public List<StudentSummary> findStudentsForSubject(
            @PathVariable("subjectId") Long subjectId,
            JwtAuthenticationToken authentication
    ) {
        boolean administrator = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMINISTRATOR"));

        return service.findStudentsForSubject(
                subjectId, authentication.getToken(), administrator);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Enrollment create(@Valid @RequestBody EnrollmentRequest request) {
        return service.create(request.studentId(), request.studyProgramId(),
                request.startDate(), request.endDate());
    }

    @PutMapping("/{id}")
    public Enrollment update(@PathVariable("id") Long id,
                             @Valid @RequestBody EnrollmentRequest request) {
        return service.update(id, request.studentId(), request.studyProgramId(),
                request.startDate(), request.endDate());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }

    @GetMapping("/students/{studentId}/advancement")
    public EnrollmentService.AdvancementStatus getAdvancementStatus(
            @PathVariable("studentId") Long studentId,
            JwtAuthenticationToken authentication
    ) {
        return service.getAdvancementStatus(studentId, authentication.getToken());
    }

    @PostMapping("/students/{studentId}/advancement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void advance(
            @PathVariable("studentId") Long studentId,
            @Valid @RequestBody AdvancementRequest request,
            JwtAuthenticationToken authentication
    ) {
        service.advance(studentId, request.targetYear(), authentication.getToken());
    }

    public record AdvancementRequest(@NotNull @Positive Integer targetYear) {}

    public record EnrollmentRequest(
            @NotNull @Positive Long studentId,
            @NotNull @Positive Long studyProgramId,
            @NotNull LocalDate startDate,
            LocalDate endDate
    ) {}
}