package com.fin.tiseo.curriculum_service.service;

import com.fin.tiseo.curriculum_service.entity.StudyProgram;
import com.fin.tiseo.curriculum_service.repository.StudyProgramRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyProgramService {

    private final StudyProgramRepository repository;

    public List<StudyProgram> findAll() {
        return repository.findAll();
    }

    @Transactional
    public StudyProgram create(StudyProgram request) {
        return save(new StudyProgram(), request);
    }

    @Transactional
    public StudyProgram update(Long id, StudyProgram request) {
        StudyProgram program = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Studijski program nije pronađen."));
        return save(program, request);
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    private StudyProgram save(StudyProgram program, StudyProgram request) {
        program.setName(request.getName().trim());
        program.setDescription(request.getDescription());
        program.setNoOfSemesters(request.getNoOfSemesters());
        program.setNoOfStudents(request.getNoOfStudents());
        program.setTotalECTS(request.getTotalECTS());
        program.setType(request.getType());
        return repository.save(program);
    }
}