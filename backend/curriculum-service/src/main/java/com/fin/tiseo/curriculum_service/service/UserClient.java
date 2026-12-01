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
}