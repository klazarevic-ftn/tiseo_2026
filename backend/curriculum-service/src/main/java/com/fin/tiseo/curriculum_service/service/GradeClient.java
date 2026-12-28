package com.fin.tiseo.curriculum_service.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.time.LocalDate;

@Service
public class GradeClient {

    private final RestClient client;

    public GradeClient(RestClient.Builder builder,
                       @Value("${services.grading.url}") String url) {
        this.client = builder.baseUrl(url).build();
    }

    public List<PassedGrade> findMyPassedGrades(Jwt jwt) {
        return readPassedGrades("/api/grades/me/passed", jwt);
    }

    public List<PassedGrade> findPassedGrades(Long studentId, Jwt jwt) {
        return readPassedGrades("/api/grades/students/{studentId}/passed", jwt, studentId);
    }

    private List<PassedGrade> readPassedGrades(String path, Jwt jwt, Object... variables) {
        RestClient.RequestHeadersSpec<?> request = client.get().uri(path, variables);
        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));

        PassedGrade[] grades = request.retrieve().body(PassedGrade[].class);
        return grades == null ? List.of() : List.of(grades);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PassedGrade(Long studentId, Long subjectId, LocalDate passedOn) {}
}