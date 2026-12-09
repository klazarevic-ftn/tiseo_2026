package com.fin.tiseo.curriculum_service.service;

import com.fin.tiseo.curriculum_service.entity.Subject;
import com.fin.tiseo.curriculum_service.entity.SubjectEnrollment;
import com.fin.tiseo.curriculum_service.repository.SubjectEnrollmentRepository;
import com.fin.tiseo.curriculum_service.repository.SubjectRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubjectEnrollmentService {

    private final SubjectEnrollmentRepository repository;

    public List<Long> findStudentIds(Long subjectId) {
        return repository.findBySubjectId(subjectId).stream()
                .map(SubjectEnrollment::getStudentId)
                .toList();
    }

    public List<Subject> findSubjects(Long studentId) {
        return repository.findByStudentId(studentId).stream()
                .map(SubjectEnrollment::getSubject)
                .toList();
    }
}