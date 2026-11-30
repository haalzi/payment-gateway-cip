package com.collega.paymentgateway.dto;

import com.collega.paymentgateway.entity.TransactionStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentResponse(
        String transactionId,
        String orderId,
        TransactionStatus status,
        String corebankReference,
        String billerReference,
        String message
) {
}
