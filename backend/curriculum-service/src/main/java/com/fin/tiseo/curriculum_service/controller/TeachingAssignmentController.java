package com.fin.tiseo.curriculum_service.controller;

import com.fin.tiseo.curriculum_service.entity.TeachingAssignment;
import com.fin.tiseo.curriculum_service.entity.TeachingRole;
import com.fin.tiseo.curriculum_service.service.TeachingAssignmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@RestController
@RequestMapping("/api/teaching-assignments")
@RequiredArgsConstructor
public class TeachingAssignmentController {

    private final TeachingAssignmentService service;

    @GetMapping("/me")
    public List<TeachingAssignment> findMine(JwtAuthenticationToken authentication) {
        return service.findMine(authentication.getToken());
    }

    @GetMapping(params = {"subjectId", "!teachingStaffId"})
    public List<TeachingAssignment> findBySubjectId(@RequestParam("subjectId") Long subjectId) {
        return service.findBySubjectId(subjectId);
    }

    @GetMapping(params = {"teachingStaffId", "!subjectId"})
    public List<TeachingAssignment> findByTeachingStaffId(
            @RequestParam("teachingStaffId") Long teachingStaffId
    ) {
        return service.findByTeachingStaffId(teachingStaffId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeachingAssignment create(@Valid @RequestBody TeachingAssignmentRequest request) {
        return service.create(request.subjectId(), request.teachingStaffId(), request.role());
    }

    @PutMapping("/{id}")
    public TeachingAssignment update(@PathVariable("id") Long id,
                                     @Valid @RequestBody TeachingAssignmentRequest request) {
        return service.update(id, request.subjectId(), request.teachingStaffId(), request.role());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }

    public record TeachingAssignmentRequest(
            @NotNull @Positive Long subjectId,
            @NotNull @Positive Long teachingStaffId,
            @NotNull TeachingRole role
    ) {}
}