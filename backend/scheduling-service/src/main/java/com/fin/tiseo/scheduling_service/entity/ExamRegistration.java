package com.fin.tiseo.scheduling_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "exam_registrations",
        uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "exam_id"})
)
@Getter
@Setter
@NoArgsConstructor
public class ExamRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exam_id", nullable = false)
    private Exam exam;

    @Column(name = "charge_transaction_id", nullable = false, unique = true)
    private Long chargeTransactionId;

    @Column(name = "refund_transaction_id", unique = true)
    private Long refundTransactionId;
}