package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Exam;
import com.fin.tiseo.scheduling_service.repository.ExamRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExamService {

    private final ExamRepository repository;

    public ExamDetails findById(Long id) {
        Exam exam = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Ispit nije pronađen."));

        return new ExamDetails(
                exam.getId(),
                exam.getSubjectId(),
                exam.getStartTime(),
                exam.getTeachingStaffId());
    }

    public List<Exam> findByRoom(
            Long roomId, LocalDateTime from, LocalDateTime to
    ) {
        return repository.findByRoom_IdAndStartTimeBetweenOrderByStartTime(
                roomId, from, to);
    }

    public record ExamDetails(
            Long id,
            Long subjectId,
            LocalDateTime startTime,
            Long teachingStaffId
    ) {}
}