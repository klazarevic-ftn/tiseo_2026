package com.fin.tiseo.scheduling_service.controller;

import com.fin.tiseo.scheduling_service.entity.Room;
import com.fin.tiseo.scheduling_service.service.RoomService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService service;

    @GetMapping
    public List<Room> findAll() {
        return service.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Room create(@Valid @RequestBody Room request) {
        return service.create(request.getName(), request.getCapacity());
    }

    @PutMapping("/{id}")
    public Room update(@PathVariable("id") Long id, @Valid @RequestBody Room request) {
        return service.update(id, request.getName(), request.getCapacity());
    }
}