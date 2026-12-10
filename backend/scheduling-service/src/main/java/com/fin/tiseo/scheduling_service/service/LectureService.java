package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Lecture;
import com.fin.tiseo.scheduling_service.repository.LectureRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LectureService {

    private final LectureRepository repository;

    public List<Lecture> findByRoom(
            Long roomId, LocalDateTime from, LocalDateTime to
    ) {
        return repository.findByRoom_IdAndStartTimeBetweenOrderByStartTime(
                roomId, from, to);
    }
}