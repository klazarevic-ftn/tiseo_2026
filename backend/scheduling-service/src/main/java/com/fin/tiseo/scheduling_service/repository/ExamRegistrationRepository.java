package com.fin.tiseo.scheduling_service.repository;

import com.fin.tiseo.scheduling_service.entity.ExamRegistration;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamRegistrationRepository
        extends JpaRepository<ExamRegistration, Long> {

    List<ExamRegistration> findByStudentIdAndRefundTransactionIdIsNull(Long studentId);

    boolean existsByStudentIdAndExam_IdInAndRefundTransactionIdIsNull(
            Long studentId, List<Long> examIds);
}