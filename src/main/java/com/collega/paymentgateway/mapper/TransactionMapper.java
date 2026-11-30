package com.collega.paymentgateway.mapper;

import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.entity.Transaction;
import org.springframework.stereotype.Component;

@Component
public class TransactionMapper {

    public PaymentResponse toResponse(Transaction transaction, String message) {
        return new PaymentResponse(
                transaction.getId() != null ? transaction.getId().toString() : null,
                transaction.getOrderId(),
                transaction.getStatus(),
                transaction.getCorebankReference(),
                transaction.getBillerReference(),
                message
        );
    }

    public PaymentResponse toResponse(Transaction transaction) {
        return toResponse(transaction, null);
    }
}
