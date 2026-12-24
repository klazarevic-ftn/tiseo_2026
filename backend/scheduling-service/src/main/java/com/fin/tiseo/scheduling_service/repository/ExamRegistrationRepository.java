package com.fin.tiseo.scheduling_service.repository;

import com.fin.tiseo.scheduling_service.entity.ExamRegistration;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ExamRegistrationRepository
        extends JpaRepository<ExamRegistration, Long> {

    List<ExamRegistration> findByStudentIdAndRefundTransactionIdIsNull(Long studentId);

    boolean existsByStudentIdAndExam_IdInAndRefundTransactionIdIsNull(
            Long studentId, List<Long> examIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ExamRegistration> findByIdInOrderByIdAsc(List<Long> registrationIds);

    List<ExamRegistration> findByExam_IdAndRefundTransactionIdIsNull(Long examId);
}