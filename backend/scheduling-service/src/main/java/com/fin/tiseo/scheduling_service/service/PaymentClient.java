package com.fin.tiseo.scheduling_service.service;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class PaymentClient {

    private final RestClient client;

    public PaymentClient(RestClient.Builder builder,
                         @Value("${services.payment.url}") String url) {
        this.client = builder.baseUrl(url).build();
    }

    public List<Long> chargeExamRegistrations(Long studentId, List<Long> examIds) {
        return post("/internal/exam-fees/charges", new ChargeRequest(studentId, examIds));
    }

    public List<Long> refundExamRegistrations(Long studentId, List<Long> chargeIds) {
        return post("/internal/exam-fees/refunds", new RefundRequest(studentId, chargeIds));
    }

    private List<Long> post(String path, Object body) {
        RestClient.RequestBodySpec request = client.post().uri(path);
        request.body(body);

        Long[] transactionIds = request.retrieve().body(Long[].class);
        return List.of(transactionIds);
    }

    private record ChargeRequest(Long studentId, List<Long> examIds) {}

    private record RefundRequest(Long studentId, List<Long> chargeIds) {}
}