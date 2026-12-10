package com.fin.tiseo.grading_service.service;

import com.fin.tiseo.grading_service.entity.ExamAttempt;
import com.fin.tiseo.grading_service.repository.ExamAttemptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ExamAttemptService {

    private final ExamAttemptRepository repository;

    @Transactional
    public void recordPoints(Long subjectId, Long attemptId, int points) {
        ExamAttempt attempt = repository.findById(attemptId)
                .filter(item -> item.getAssessment().getSubjectId().equals(subjectId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Polaganje ispita nije pronađeno."));

        attempt.setPoints(points);
        attempt.setGraded(true);
    }
}