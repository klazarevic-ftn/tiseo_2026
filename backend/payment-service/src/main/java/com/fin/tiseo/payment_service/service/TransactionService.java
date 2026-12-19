package com.fin.tiseo.payment_service.service;

import com.fin.tiseo.payment_service.entity.StudentAccount;
import com.fin.tiseo.payment_service.entity.Transaction;
import com.fin.tiseo.payment_service.repository.StudentAccountRepository;
import com.fin.tiseo.payment_service.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransactionService {

    private final TransactionRepository repository;
    private final StudentAccountRepository accountRepository;

    public List<Transaction> findAll(Long studentAccountId) {
        return studentAccountId == null ? repository.findAll()
                : repository.findByStudentAccountId(studentAccountId);
    }

    public Transaction findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Transakcija nije pronađena."));
    }

    @Transactional
    public Transaction create(Transaction request) {
        if (request.getId() != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Nova transakcija ne sme imati ID.");
        }

        BigDecimal amount = request.getAmount();
        if (amount == null || amount.signum() >= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 17) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Iznos troška mora biti negativan i imati najviše dve decimale. "
                            + "Priliv sredstava evidentirajte kao uplatu.");
        }

        if (request.getPurpose() == null || request.getPurpose().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unesite svrhu transakcije.");
        }

        if (request.getStudentAccount() == null || request.getStudentAccount().getId() == null
                || request.getStudentAccount().getId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Potreban je ID računa studenta.");
        }

        StudentAccount account = accountRepository.findByIdForUpdate(request.getStudentAccount().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Račun studenta nije pronađen."));

        BigDecimal balance = account.getBalance().add(amount);
        if (balance.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nema dovoljno sredstava na računu.");
        }

        Transaction transaction = new Transaction();
        transaction.setStudentAccount(account);
        transaction.setPurpose(request.getPurpose());
        transaction.setAmount(amount);
        transaction.setCreatedAt(OffsetDateTime.now());
        account.setBalance(balance);
        accountRepository.save(account);
        return repository.saveAndFlush(transaction);
    }

    @Transactional
    public List<Long> chargeExamRegistrations(Long studentId, List<Long> examIds) {
        StudentAccount account = accountRepository.findByStudentIdForUpdate(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Račun studenta nije pronađen."));

        BigDecimal fee = BigDecimal.valueOf(200);
        BigDecimal total = fee.multiply(BigDecimal.valueOf(examIds.size()));
        BigDecimal balance = account.getBalance().subtract(total);

        if (balance.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nema dovoljno sredstava na računu.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        List<Long> transactionIds = examIds.stream()
                .map(examId -> saveExamTransaction(account, "Prijava ispita", fee.negate(), now))
                .toList();

        account.setBalance(balance);
        return transactionIds;
    }

    @Transactional
    public List<Long> refundExamRegistrations(Long studentId, List<Long> chargeIds) {
        StudentAccount account = accountRepository.findByStudentIdForUpdate(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Račun studenta nije pronađen."));

        List<Transaction> charges = chargeIds.stream()
                .distinct()
                .map(chargeId -> repository.findById(chargeId)
                        .filter(charge -> account.getId().equals(charge.getStudentAccount().getId())
                                && charge.getAmount().signum() < 0)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST, "Neka od izabranih naplata nije pronađena.")))
                .toList();

        OffsetDateTime now = OffsetDateTime.now();

        return charges.stream().map(charge -> {
            BigDecimal amount = charge.getAmount().negate();
            account.setBalance(account.getBalance().add(amount));
            return saveExamTransaction(account, "Odjava ispita", amount, now);
        }).toList();
    }

    private Long saveExamTransaction(
            StudentAccount account, String purpose, BigDecimal amount, OffsetDateTime now
    ) {
        Transaction transaction = new Transaction();
        transaction.setStudentAccount(account);
        transaction.setPurpose(purpose);
        transaction.setAmount(amount);
        transaction.setCreatedAt(now);
        return repository.save(transaction).getId();
    }
}