package com.fin.tiseo.grading_service.service;

import java.time.LocalDateTime;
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
        RestClient.RequestHeadersSpec<?> request =
                client.get().uri("/api/exams/{id}", examId);

        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));

        try {
            return request.retrieve().body(ExamDetails.class);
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
}