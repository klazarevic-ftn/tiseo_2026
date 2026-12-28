package com.fin.tiseo.curriculum_service.controller;

import com.fin.tiseo.curriculum_service.entity.Semester;
import com.fin.tiseo.curriculum_service.entity.Subject;
import com.fin.tiseo.curriculum_service.service.SubjectEnrollmentService;
import com.fin.tiseo.curriculum_service.service.SubjectService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/subjects")
@RequiredArgsConstructor
public class SubjectController {

    private final SubjectService service;
    private final SubjectEnrollmentService subjectEnrollments;

    @GetMapping
    public List<Subject> findByStudyProgramId(@RequestParam("studyProgramId") Long studyProgramId) {
        return service.findByStudyProgramId(studyProgramId);
    }

    @GetMapping("/me/program")
    public List<Subject> findMyProgramSubjects(JwtAuthenticationToken authentication) {
        return service.findMyProgramSubjects(authentication.getToken());
    }

    @GetMapping("/me/unpassed")
    public List<Subject> findMyUnpassedSubjects(JwtAuthenticationToken authentication) {
        return subjectEnrollments.findMyUnpassedSubjects(authentication.getToken());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Subject create(@Valid @RequestBody SubjectRequest request) {
        return service.create(request.name(), request.description(),
                request.studyYear(), request.ects(), request.semester(), request.studyProgramId());
    }

    @PutMapping("/{id}")
    public Subject update(@PathVariable("id") Long id,
                          @Valid @RequestBody SubjectRequest request) {
        return service.update(id, request.name(), request.description(),
                request.studyYear(), request.ects(), request.semester(), request.studyProgramId());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }

    @GetMapping("/students/{studentId}/unpassed")
    public List<Subject> findUnpassedSubjects(
            @PathVariable("studentId") Long studentId,
            JwtAuthenticationToken authentication
    ) {
        return subjectEnrollments.findUnpassedSubjects(studentId, authentication.getToken());
    }

    public record SubjectRequest(
            @NotBlank @Size(max = 255) String name,
            @NotBlank String description,
            @NotNull @Positive Integer studyYear,
            @NotNull @Positive Integer ects,
            @NotNull Semester semester,
            @NotNull @Positive Long studyProgramId
    ) {}
}