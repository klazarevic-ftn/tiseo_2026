package com.fin.tiseo.curriculum_service.service;

import com.fin.tiseo.curriculum_service.entity.Subject;
import com.fin.tiseo.curriculum_service.entity.TeachingAssignment;
import com.fin.tiseo.curriculum_service.entity.TeachingRole;
import com.fin.tiseo.curriculum_service.repository.SubjectRepository;
import com.fin.tiseo.curriculum_service.repository.TeachingAssignmentRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.jwt.Jwt;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeachingAssignmentService {

    private final TeachingAssignmentRepository repository;
    private final SubjectRepository subjects;
    private final UserClient users;

    public List<TeachingAssignment> findBySubjectId(Long subjectId) {
        return repository.findBySubjectId(subjectId);
    }

    public List<TeachingAssignment> findByTeachingStaffId(Long teachingStaffId) {
        return repository.findByTeachingStaffId(teachingStaffId);
    }

    public List<TeachingAssignment> findMine(Jwt jwt) {
        Long staffId = users.currentStaffId(jwt);
        return staffId == null ? List.of() : findByTeachingStaffId(staffId);
    }

    @Transactional
    public TeachingAssignment create(Long subjectId, Long teachingStaffId, TeachingRole role) {
        return save(new TeachingAssignment(), subjectId, teachingStaffId, role);
    }

    @Transactional
    public TeachingAssignment update(Long id, Long subjectId, Long teachingStaffId,
                                     TeachingRole role) {
        TeachingAssignment assignment = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Angažovanje nije pronađeno."));
        return save(assignment, subjectId, teachingStaffId, role);
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    private TeachingAssignment save(TeachingAssignment assignment, Long subjectId,
                                    Long teachingStaffId, TeachingRole role) {
        var subjectLookup = role == TeachingRole.PROF
                ? subjects.findForUpdateById(subjectId)
                : subjects.findById(subjectId);

        Subject subject = subjectLookup.orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Predmet nije pronađen."));

        if (role == TeachingRole.PROF && repository.findBySubjectId(subjectId).stream()
                .anyMatch(existing -> existing.getRole() == TeachingRole.PROF
                        && !existing.getId().equals(assignment.getId()))) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Predmet već ima glavnog profesora.");
        }

        assignment.setSubject(subject);
        assignment.setTeachingStaffId(teachingStaffId);
        assignment.setRole(role);
        return repository.save(assignment);
    }
}