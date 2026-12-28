package com.fin.tiseo.scheduling_service.service;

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
public class CurriculumClient {

    private final RestClient client;

    public CurriculumClient(RestClient.Builder builder,
                            @Value("${services.curriculum.url}") String url) {
        this.client = builder.baseUrl(url).build();
    }

    public List<StudyProgram> findPrograms(Jwt jwt) {
        return readList("/api/study-programs", jwt, StudyProgram[].class);
    }

    public List<Subject> findSubjects(Long programId, Jwt jwt) {
        return readList("/api/subjects?studyProgramId={id}", jwt, Subject[].class, programId);
    }

    public List<Subject> findMyProgramSubjects(Jwt jwt) {
        return readList("/api/subjects/me/program", jwt, Subject[].class);
    }

    public List<Subject> findMyUnpassedSubjects(Jwt jwt) {
        return readList("/api/subjects/me/unpassed", jwt, Subject[].class);
    }

    public List<TeachingAssignment> findAssignments(Long subjectId, Jwt jwt) {
        return readList("/api/teaching-assignments?subjectId={id}",
                jwt, TeachingAssignment[].class, subjectId);
    }

    public int countEnrolledStudents(Long subjectId, Jwt jwt) {
        return readList("/api/enrollments/subject/{id}/students",
                jwt, StudentSummary[].class, subjectId).size();
    }

    public List<Subject> findUnpassedSubjects(Long studentId, Jwt jwt) {
        return readList("/api/subjects/students/{studentId}/unpassed",
                jwt, Subject[].class, studentId);
    }

    private <T> List<T> readList(
            String path, Jwt jwt, Class<T[]> responseType, Object... variables
    ) {
        RestClient.RequestHeadersSpec<?> request = client.get().uri(path, variables);
        request.headers(headers -> headers.setBearerAuth(jwt.getTokenValue()));

        try {
            T[] items = request.retrieve().body(responseType);
            return items == null ? List.of() : List.of(items);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Servis za studijske programe trenutno nije dostupan.",
                    exception);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StudyProgram(Long id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Subject(Long id, String name, Integer studyYear, String semester) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TeachingAssignment(Long teachingStaffId, String role) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StudentSummary(Long id) {}
}