package com.fin.tiseo.grading_service.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SchedulingClient {

    private final RestClient client;

    public SchedulingClient(@Value("${services.scheduling.url}") String url) {
        this.client = RestClient.builder().baseUrl(url).build();
    }

    public ExamDetails findExam(Long examId, Jwt jwt) {
        return get("/api/exams/{id}", examId, jwt, ExamDetails.class);
    }

    public List<RegisteredStudent> findRegistrations(Long examId, Jwt jwt) {
        RegisteredStudent[] registrations = get(
                "/api/exams/{id}/registrations", examId, jwt, RegisteredStudent[].class);

        return registrations == null ? List.of() : List.of(registrations);
    }

    private <T> T get(String path, Long examId, Jwt jwt, Class<T> type) {
        RestClient.RequestHeadersSpec<?> request = client.get().uri(path, examId);
        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));

        try {
            return request.retrieve().body(type);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Servis za raspored trenutno nije dostupan.",
                    exception);
        }
    }

    public record ExamDetails(
            Long id,
            Long subjectId,
            LocalDateTime startTime,
            Long teachingStaffId
    ) {}

    public record RegisteredStudent(Long registrationId, Long studentId, Long chargeTransactionId) {}
}