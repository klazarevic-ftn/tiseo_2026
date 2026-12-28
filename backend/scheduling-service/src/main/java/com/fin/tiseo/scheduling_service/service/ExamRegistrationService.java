package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Exam;
import com.fin.tiseo.scheduling_service.entity.ExamRegistration;
import com.fin.tiseo.scheduling_service.repository.ExamRegistrationRepository;
import com.fin.tiseo.scheduling_service.repository.ExamRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ExamRegistrationService {

    private final ExamRegistrationRepository repository;
    private final ExamRepository exams;
    private final UserClient users;
    private final CurriculumClient curriculum;
    private final PaymentClient payment;

    @Transactional(readOnly = true)
    public List<RegistrationRow> findMine(Jwt jwt) {
        return findActiveRegistrations(users.currentStudentIds(jwt));
    }

    @Transactional(readOnly = true)
    public List<RegistrationRow> findForStudent(Long studentId) {
        return findActiveRegistrations(List.of(studentId));
    }

    private List<RegistrationRow> findActiveRegistrations(List<Long> studentIds) {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Europe/Belgrade"));

        return studentIds.stream()
                .flatMap(studentId ->
                        repository.findByStudentIdAndRefundTransactionIdIsNull(studentId).stream())
                .filter(registration -> registration.getExam().getStartTime().isAfter(now))
                .map(this::toRow)
                .sorted(Comparator.comparing(RegistrationRow::startTime))
                .toList();
    }

    @Transactional
    public void register(List<Long> examIds, Jwt jwt) {
        Long studentId = users.currentStudentIds(jwt).stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Prijava ispita je dostupna studentima."));

        register(studentId, examIds, curriculum.findMyUnpassedSubjects(jwt));
    }

    @Transactional
    public void registerForStudent(Long studentId, List<Long> examIds, Jwt jwt) {
        register(studentId, examIds, curriculum.findUnpassedSubjects(studentId, jwt));
    }

    private void register(
            Long studentId,
            List<Long> examIds,
            List<CurriculumClient.Subject> eligibleSubjects
    ) {
        Set<Long> eligibleSubjectIds = Set.copyOf(eligibleSubjects.stream()
                .map(CurriculumClient.Subject::id)
                .toList());

        List<Long> selectedIds = examIds.stream().distinct().toList();
        List<Exam> selectedExams = exams.findByIdInOrderByIdAsc(selectedIds);
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Europe/Belgrade"));

        if (selectedExams.size() != selectedIds.size()
                || selectedExams.stream().anyMatch(exam ->
                !exam.getStartTime().isAfter(now)
                        || !eligibleSubjectIds.contains(exam.getSubjectId()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Neki od izabranih ispita nisu dostupni za prijavu.");
        }

        if (repository.existsByStudentIdAndExam_IdInAndRefundTransactionIdIsNull(
                studentId, selectedIds)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Za neki od izabranih termina već postoji prijava.");
        }

        List<Long> orderedExamIds = selectedExams.stream().map(Exam::getId).toList();
        List<Long> chargeIds;

        try {
            chargeIds = payment.chargeExamRegistrations(studentId, orderedExamIds);
        } catch (HttpClientErrorException.Conflict exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nema dovoljno sredstava na računu.");
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Servis za plaćanja trenutno nije dostupan.");
        }

        List<ExamRegistration> registrations = new ArrayList<>();

        for (int index = 0; index < selectedExams.size(); index++) {
            ExamRegistration registration = new ExamRegistration();
            registration.setStudentId(studentId);
            registration.setExam(selectedExams.get(index));
            registration.setChargeTransactionId(chargeIds.get(index));
            registrations.add(registration);
        }

        repository.saveAll(registrations);
    }

    @Transactional
    public void withdraw(List<Long> registrationIds, Jwt jwt) {
        withdraw(registrationIds, users.currentStudentIds(jwt));
    }

    @Transactional
    public void withdrawForStudent(Long studentId, List<Long> registrationIds) {
        withdraw(registrationIds, List.of(studentId));
    }

    private void withdraw(List<Long> registrationIds, List<Long> studentIds) {
        List<Long> selectedIds = registrationIds.stream().distinct().toList();
        List<ExamRegistration> selected = repository.findByIdInOrderByIdAsc(selectedIds);

        if (selected.isEmpty() || selected.size() != selectedIds.size()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Neka od izabranih prijava nije pronađena.");
        }

        Long studentId = selected.getFirst().getStudentId();
        if (!studentIds.contains(studentId)
                || selected.stream().anyMatch(registration ->
                !studentId.equals(registration.getStudentId()))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Izabrane prijave nisu dostupne za odjavu.");
        }

        List<ExamRegistration> pending = selected.stream()
                .filter(registration -> registration.getRefundTransactionId() == null)
                .toList();

        if (pending.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Europe/Belgrade"));
        if (pending.stream().anyMatch(registration ->
                !registration.getExam().getStartTime().isAfter(now))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Nije moguće odjaviti ispit koji je već počeo.");
        }

        List<Long> chargeIds = pending.stream()
                .map(ExamRegistration::getChargeTransactionId)
                .toList();

        List<Long> refundIds;
        try {
            refundIds = payment.refundExamRegistrations(studentId, chargeIds);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Servis za plaćanja trenutno nije dostupan.");
        }

        for (int index = 0; index < pending.size(); index++) {
            pending.get(index).setRefundTransactionId(refundIds.get(index));
        }
    }

    private RegistrationRow toRow(ExamRegistration registration) {
        Exam exam = registration.getExam();
        return new RegistrationRow(
                registration.getId(),
                exam.getId(),
                exam.getSubjectId(),
                exam.getStartTime(),
                exam.getRoom().getName(),
                exam.getTeachingStaffId());
    }

    public record RegistrationRow(
            Long registrationId,
            Long examId,
            Long subjectId,
            LocalDateTime startTime,
            String roomName,
            Long teachingStaffId
    ) {}
}