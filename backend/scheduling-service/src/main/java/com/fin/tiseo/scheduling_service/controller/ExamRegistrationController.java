package com.fin.tiseo.scheduling_service.controller;

import com.fin.tiseo.scheduling_service.service.ExamRegistrationService;
import com.fin.tiseo.scheduling_service.service.ExamRegistrationService.RegistrationRow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/exam-registrations")
@RequiredArgsConstructor
public class ExamRegistrationController {

    private final ExamRegistrationService service;

    @GetMapping("/me")
    public List<RegistrationRow> findMine(JwtAuthenticationToken authentication) {
        return service.findMine(authentication.getToken());
    }

    @PostMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(
            @Valid @RequestBody RegistrationRequest request,
            JwtAuthenticationToken authentication
    ) {
        service.register(request.examIds(), authentication.getToken());
    }

    @PostMapping("/me/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(
            @Valid @RequestBody WithdrawalRequest request,
            JwtAuthenticationToken authentication
    ) {
        service.withdraw(request.registrationIds(), authentication.getToken());
    }

    @GetMapping("/students/{studentId}")
    public List<RegistrationRow> findForStudent(@PathVariable("studentId") Long studentId) {
        return service.findForStudent(studentId);
    }

    @PostMapping("/students/{studentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registerForStudent(
            @PathVariable("studentId") Long studentId,
            @Valid @RequestBody RegistrationRequest request,
            JwtAuthenticationToken authentication
    ) {
        service.registerForStudent(studentId, request.examIds(), authentication.getToken());
    }

    @PostMapping("/students/{studentId}/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdrawForStudent(
            @PathVariable("studentId") Long studentId,
            @Valid @RequestBody WithdrawalRequest request
    ) {
        service.withdrawForStudent(studentId, request.registrationIds());
    }

    public record RegistrationRequest(@NotEmpty List<@NotNull @Positive Long> examIds) {}

    public record WithdrawalRequest(@NotEmpty List<@NotNull @Positive Long> registrationIds) {}
}