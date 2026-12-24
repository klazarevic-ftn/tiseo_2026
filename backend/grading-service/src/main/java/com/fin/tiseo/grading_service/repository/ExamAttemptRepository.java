package com.fin.tiseo.grading_service.repository;

import com.fin.tiseo.grading_service.entity.ExamAttempt;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamAttemptRepository extends JpaRepository<ExamAttempt, Long> {

    List<ExamAttempt> findByExamId(Long examId);

    Optional<ExamAttempt> findByTransactionId(Long transactionId);
}