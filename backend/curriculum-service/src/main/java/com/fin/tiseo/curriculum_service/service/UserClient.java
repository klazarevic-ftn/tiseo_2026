package com.fin.tiseo.curriculum_service.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.util.List;

@Service
public class UserClient {

    private final RestClient client;

    public UserClient(RestClient.Builder builder,
                      @Value("${services.user.url}") String url) {
        this.client = builder.baseUrl(url).build();
    }

    public Long currentStaffId(Jwt jwt) {
        Profile profile = currentProfile(jwt);
        return profile == null || profile.staff() == null ? null : profile.staff().id();
    }

    public List<Long> currentStudentIds(Jwt jwt) {
        Profile profile = currentProfile(jwt);
        if (profile == null || profile.students() == null) {
            return List.of();
        }
        return profile.students().stream().map(Student::id).toList();
    }

    public List<StudentSummary> findStudentSummaries(List<Long> studentIds, Jwt jwt) {
        if (studentIds.isEmpty()) {
            return List.of();
        }

        RestClient.RequestBodySpec request = client.post().uri("/api/students/lookup");
        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));
        request.body(studentIds);

        StudentSummary[] students = request.retrieve().body(StudentSummary[].class);
        return students == null ? List.of() : List.of(students);
    }

    private Profile currentProfile(Jwt jwt) {
        RestClient.RequestHeadersSpec<?> request =
                client.get().uri("/api/users/me");
        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));
        return request.retrieve().body(Profile.class);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Profile(Staff staff, List<Student> students) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Staff(Long id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Student(Long id) {}

    public record StudentSummary(Long id, String index, String firstName, String lastName) {}
}