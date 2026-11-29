package com.fin.tiseo.payment_service.service;

import com.fin.tiseo.payment_service.entity.Payment;
import com.fin.tiseo.payment_service.entity.StudentAccount;
import com.fin.tiseo.payment_service.entity.Transaction;
import com.fin.tiseo.payment_service.repository.PaymentRepository;
import com.fin.tiseo.payment_service.repository.StudentAccountRepository;
import com.fin.tiseo.payment_service.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private final PaymentRepository repository;
    private final TransactionRepository transactionRepository;
    private final StudentAccountRepository accountRepository;

    public List<Payment> findAll(Long studentId) {
        return repository.findByStudentAccount_StudentId(studentId);
    }

    public Payment findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Uplata nije pronađena."
                ));
    }

    @Transactional
    public Payment create(Long studentId, BigDecimal amount, OffsetDateTime receivedAt) {
        if (studentId == null || studentId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Potreban je važeći ID studenta."
            );
        }

        if (amount == null || amount.signum() <= 0
                || amount.scale() > 2
                || (long) amount.precision() - amount.scale() > 7) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Iznos uplate mora biti pozitivan i imati najviše 7 cifara "
                            + "pre i dve cifre posle decimalnog zareza."
            );
        }

        StudentAccount account = accountRepository.findByStudentIdForUpdate(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Račun studenta nije pronađen."
                ));

        BigDecimal newBalance = account.getBalance().add(amount);
        if (newBalance.precision() - newBalance.scale() > 7) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Stanje računa premašuje dozvoljeni iznos."
            );
        }

        OffsetDateTime now = OffsetDateTime.now();

        Transaction transaction = new Transaction();
        transaction.setStudentAccount(account);
        transaction.setPurpose("Uplata");
        transaction.setAmount(amount);
        transaction.setCreatedAt(now);
        transaction = transactionRepository.save(transaction);

        Payment payment = new Payment();
        payment.setStudentAccount(account);
        payment.setTransaction(transaction);
        payment.setAmount(amount);
        payment.setReceivedAt(receivedAt == null ? now : receivedAt);

        account.setBalance(newBalance);
        accountRepository.save(account);

        return repository.saveAndFlush(payment);
    }
}