package com.fin.tiseo.grading_service.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
public class UserClient {

    private final RestClient client;

    public UserClient(@Value("${services.user.url}") String url) {
        this.client = RestClient.builder().baseUrl(url).build();
    }

    public List<Long> currentStudentIds(Jwt jwt) {
        Profile profile = read("/api/users/me", jwt, Profile.class);
        if (profile == null || profile.students() == null) {
            return List.of();
        }

        return profile.students().stream().map(Student::id).toList();
    }

    public String findProfessorName(Long teachingStaffId, Jwt jwt, boolean administrator) {
        UserName professor;

        if (administrator) {
            Staff staff = read("/api/teaching-staff/{id}", jwt, Staff.class, teachingStaffId);
            professor = staff.user();
        } else {
            Profile profile = read("/api/users/me", jwt, Profile.class);
            if (profile == null || profile.staff() == null
                    || !teachingStaffId.equals(profile.staff().id())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }

            professor = profile.user();
        }

        return professor.firstName() + " " + professor.lastName();
    }

    private <T> T read(String path, Jwt jwt, Class<T> type, Object... variables) {
        RestClient.RequestHeadersSpec<?> request = client.get().uri(path, variables);
        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));

        try {
            return request.retrieve().body(type);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Korisnički servis trenutno nije dostupan.",
                    exception);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Profile(UserName user, List<Student> students, Staff staff) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Staff(Long id, UserName user) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UserName(String firstName, String lastName) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Student(Long id) {}
}