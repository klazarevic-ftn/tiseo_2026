package com.fin.tiseo.curriculum_service.controller;

import com.fin.tiseo.curriculum_service.entity.StudyProgram;
import com.fin.tiseo.curriculum_service.service.StudyProgramService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/study-programs")
@RequiredArgsConstructor
public class StudyProgramController {

    private final StudyProgramService service;

    @GetMapping
    public List<StudyProgram> findAll() {
        return service.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StudyProgram create(@Valid @RequestBody StudyProgram request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public StudyProgram update(@PathVariable("id") Long id,
                               @Valid @RequestBody StudyProgram request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}