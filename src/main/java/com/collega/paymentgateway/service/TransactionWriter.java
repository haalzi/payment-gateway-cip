package com.collega.paymentgateway.service;

import com.collega.paymentgateway.entity.Transaction;
import com.collega.paymentgateway.entity.TransactionStatus;
import com.collega.paymentgateway.repository.TransactionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class TransactionWriter {

    private final TransactionRepository transactionRepository;

    public TransactionWriter(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public Transaction createPending(Transaction transaction) {
        transaction.setStatus(TransactionStatus.PENDING);
        return transactionRepository.save(transaction);
    }

    @Transactional
    public Transaction finalise(UUID id, TransactionStatus status, String corebankReference, String billerReference) {
        Transaction stored = transactionRepository.findByIdForUpdate(id).orElseThrow();

        stored.setStatus(status);
        if (corebankReference != null) {
            stored.setCorebankReference(corebankReference);
        }
        if (billerReference != null) {
            stored.setBillerReference(billerReference);
        }

        return transactionRepository.saveAndFlush(stored);
    }
}
