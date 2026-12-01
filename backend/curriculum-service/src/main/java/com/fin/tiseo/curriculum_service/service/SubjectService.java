package com.fin.tiseo.curriculum_service.service;

import com.fin.tiseo.curriculum_service.entity.Semester;
import com.fin.tiseo.curriculum_service.entity.StudyProgram;
import com.fin.tiseo.curriculum_service.entity.Subject;
import com.fin.tiseo.curriculum_service.repository.StudyProgramRepository;
import com.fin.tiseo.curriculum_service.repository.SubjectRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubjectService {

    private final SubjectRepository repository;
    private final StudyProgramRepository studyPrograms;

    public List<Subject> findByStudyProgramId(Long studyProgramId) {
        return repository.findByStudyProgramId(studyProgramId);
    }

    @Transactional
    public Subject create(String name, String description, Integer studyYear, Integer ects,
                          Semester semester, Long studyProgramId) {
        return save(new Subject(), name, description, studyYear, ects, semester, studyProgramId);
    }

    @Transactional
    public Subject update(Long id, String name, String description, Integer studyYear, Integer ects,
                          Semester semester, Long studyProgramId) {
        Subject subject = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Predmet nije pronađen."));
        return save(subject, name, description, studyYear, ects, semester, studyProgramId);
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    private Subject save(Subject subject, String name, String description,
                         Integer studyYear, Integer ects, Semester semester,
                         Long studyProgramId) {
        StudyProgram program = studyPrograms.findById(studyProgramId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Studijski program nije pronađen."));

        subject.setName(name.trim());
        subject.setDescription(description);
        subject.setStudyYear(studyYear);
        subject.setEcts(ects);
        subject.setSemester(semester);
        subject.setStudyProgram(program);

        return repository.save(subject);
    }
}