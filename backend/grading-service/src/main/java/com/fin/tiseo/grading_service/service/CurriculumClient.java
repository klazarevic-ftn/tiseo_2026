package com.fin.tiseo.grading_service.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class CurriculumClient {

    private final RestClient client;

    public CurriculumClient(@Value("${services.curriculum.url}") String url) {
        this.client = RestClient.builder().baseUrl(url).build();
    }

    public boolean teachesSubject(Long subjectId, Jwt jwt) {
        RestClient.RequestHeadersSpec<?> request =
                client.get().uri("/api/teaching-assignments/me");

        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));

        TeachingAssignment[] assignments =
                request.retrieve().body(TeachingAssignment[].class);

        return assignments != null && Arrays.stream(assignments)
                .anyMatch(assignment -> subjectId.equals(assignment.subject().id()));
    }

    public Set<Long> findStudentIdsForSubject(Long subjectId, Jwt jwt) {
        RestClient.RequestHeadersSpec<?> request =
                client.get().uri("/api/enrollments/subject/{subjectId}/students", subjectId);
        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));

        RosterStudent[] students = request.retrieve().body(RosterStudent[].class);

        return students == null ? Set.of() : Arrays.stream(students)
                .map(RosterStudent::id)
                .collect(Collectors.toSet());
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RosterStudent(Long id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TeachingAssignment(Subject subject) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Subject(Long id) {}
}