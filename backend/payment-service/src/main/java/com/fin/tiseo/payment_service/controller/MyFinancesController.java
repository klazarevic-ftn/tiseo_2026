package com.fin.tiseo.payment_service.controller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fin.tiseo.payment_service.entity.StudentAccount;
import com.fin.tiseo.payment_service.service.StudentAccountService;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import com.fin.tiseo.payment_service.service.PaymentService;
import com.fin.tiseo.payment_service.service.TransactionService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/student-accounts")
public class MyFinancesController {

    private final RestClient users;
    private final StudentAccountService accounts;
    private final PaymentService payments;
    private final TransactionService transactions;

    public MyFinancesController(
            RestClient.Builder builder,
            @Value("${services.user.url}") String userUrl,
            StudentAccountService accounts,
            PaymentService payments,
            TransactionService transactions
    ) {
        this.users = builder.baseUrl(userUrl).build();
        this.accounts = accounts;
        this.payments = payments;
        this.transactions = transactions;
    }

    @GetMapping("/me")
    public StudentAccount balance(@RequestParam("studentId") Long studentId,
                                  @AuthenticationPrincipal Jwt jwt) {
        RestClient.RequestHeadersSpec<?> request =
                users.get().uri("/api/users/me");

        request.headers(headers ->
                headers.setBearerAuth(jwt.getTokenValue()));

        Profile profile = request.retrieve().body(Profile.class);

        if (profile == null || profile.students().stream()
                .noneMatch(student -> student.id().equals(studentId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return accounts.findAll(studentId).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Račun studenta nije pronađen."));
    }

    @GetMapping("/me/history")
    public History history(@RequestParam("studentId") Long studentId,
                           @AuthenticationPrincipal Jwt jwt) {
        return buildHistory(balance(studentId, jwt));
    }

    @GetMapping("/history")
    public History adminHistory(@RequestParam("studentId") Long studentId) {
        StudentAccount account = accounts.findAll(studentId).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Račun studenta nije pronađen."));

        return buildHistory(account);
    }

    private History buildHistory(StudentAccount account) {
        var paymentsForStudent = payments.findAll(account.getStudentId());
        var depositTransactionIds = paymentsForStudent.stream()
                .map(payment -> payment.getTransaction().getId())
                .toList();

        var deposits = paymentsForStudent.stream()
                .map(payment -> new Entry(
                        "uplata-" + payment.getId(), "Uplata", "Uplata",
                        payment.getReceivedAt(), payment.getAmount()));

        var costsAndRefunds = transactions.findAll(account.getId()).stream()
                .filter(transaction -> !depositTransactionIds.contains(transaction.getId()))
                .map(transaction -> new Entry(
                        "transakcija-" + transaction.getId(),
                        transaction.getAmount().signum() < 0 ? "Trošak" : "Povraćaj",
                        transaction.getPurpose(),
                        transaction.getCreatedAt(), transaction.getAmount()));

        return new History(account.getBalance(), Stream.concat(deposits, costsAndRefunds)
                .sorted((first, second) -> second.date().compareTo(first.date()))
                .toList());
    }
    
    public record History(BigDecimal balance, List<Entry> entries) {}

    public record Entry(String id, String type, String description,
                        OffsetDateTime date, BigDecimal amount) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Profile(List<Student> students) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Student(Long id) {}
}