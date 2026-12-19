package com.fin.tiseo.payment_service.controller;

import com.fin.tiseo.payment_service.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/exam-fees")
@RequiredArgsConstructor
public class ExamFeeController {

    private final TransactionService transactions;

    @PostMapping("/charges")
    public List<Long> charge(@Valid @RequestBody ChargeRequest request) {
        return transactions.chargeExamRegistrations(
                request.studentId(), request.examIds());
    }

    @PostMapping("/refunds")
    public List<Long> refund(@Valid @RequestBody RefundRequest request) {
        return transactions.refundExamRegistrations(
                request.studentId(), request.chargeIds());
    }

    public record ChargeRequest(
            @NotNull @Positive Long studentId,
            @NotEmpty List<@NotNull @Positive Long> examIds
    ) {}

    public record RefundRequest(
            @NotNull @Positive Long studentId,
            @NotEmpty List<@NotNull @Positive Long> chargeIds
    ) {}
}