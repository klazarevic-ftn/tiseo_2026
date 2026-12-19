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

        List<String> purposes = examIds.stream()
                .map(examId -> "Prijava ispita #" + examId)
                .toList();

        List<Transaction> history = repository.findByStudentAccountId(account.getId());
        var refundPurposes = new java.util.HashSet<String>();

        for (Transaction transaction : history) {
            if (transaction.getAmount().signum() > 0) {
                refundPurposes.add(transaction.getPurpose());
            }
        }

        Map<String, Long> chargeIds = new HashMap<>();
        for (Transaction transaction : history) {
            String refundPurpose = "Povraćaj za prijavu ispita #" + transaction.getId();
            if (transaction.getAmount().signum() < 0
                    && purposes.contains(transaction.getPurpose())
                    && !refundPurposes.contains(refundPurpose)) {
                chargeIds.putIfAbsent(transaction.getPurpose(), transaction.getId());
            }
        }

        List<String> newPurposes = purposes.stream()
                .distinct()
                .filter(purpose -> !chargeIds.containsKey(purpose))
                .toList();

        BigDecimal fee = BigDecimal.valueOf(200);
        BigDecimal total = fee.multiply(BigDecimal.valueOf(newPurposes.size()));
        BigDecimal balance = account.getBalance().subtract(total);

        if (balance.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nema dovoljno sredstava na računu.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        for (String purpose : newPurposes) {
            Transaction charge = new Transaction();
            charge.setStudentAccount(account);
            charge.setPurpose(purpose);
            charge.setAmount(fee.negate());
            charge.setCreatedAt(now);

            chargeIds.put(purpose, repository.save(charge).getId());
        }

        account.setBalance(balance);
        return purposes.stream().map(chargeIds::get).toList();
    }

    @Transactional
    public List<Long> refundExamRegistrations(Long studentId, List<Long> chargeIds) {
        StudentAccount account = accountRepository.findByStudentIdForUpdate(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Račun studenta nije pronađen."));

        Map<Long, Transaction> charges = new HashMap<>();
        Map<String, Long> refunds = new HashMap<>();

        for (Transaction transaction : repository.findByStudentAccountId(account.getId())) {
            if (transaction.getAmount().signum() < 0
                    && transaction.getPurpose().startsWith("Prijava ispita #")) {
                charges.put(transaction.getId(), transaction);
            } else if (transaction.getAmount().signum() > 0) {
                refunds.put(transaction.getPurpose(), transaction.getId());
            }
        }

        if (!charges.keySet().containsAll(chargeIds)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Neka od izabranih naplata nije pronađena.");
        }

        for (Long chargeId : chargeIds) {
            String purpose = "Povraćaj za prijavu ispita #" + chargeId;
            if (refunds.containsKey(purpose)) {
                continue;
            }

            BigDecimal amount = charges.get(chargeId).getAmount().negate();

            Transaction refund = new Transaction();
            refund.setStudentAccount(account);
            refund.setPurpose(purpose);
            refund.setAmount(amount);
            refund.setCreatedAt(OffsetDateTime.now());

            refunds.put(purpose, repository.save(refund).getId());
            account.setBalance(account.getBalance().add(amount));
        }

        return chargeIds.stream()
                .map(chargeId -> refunds.get("Povraćaj za prijavu ispita #" + chargeId))
                .toList();
    }
}