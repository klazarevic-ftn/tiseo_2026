package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Room;
import com.fin.tiseo.scheduling_service.repository.RoomRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class RoomService {

    private final RoomRepository repository;

    public List<Room> findAll() {
        return repository.findAll();
    }

    public Room findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Učionica nije pronađena."));
    }

    public Room create(String name, Integer capacity) {
        return save(new Room(), name, capacity);
    }

    public Room update(Long id, String name, Integer capacity) {
        return save(findById(id), name, capacity);
    }

    private Room save(Room room, String name, Integer capacity) {
        room.setName(name);
        room.setCapacity(capacity);
        return repository.save(room);
    }
}