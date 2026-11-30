package com.collega.paymentgateway.exception;

import java.util.UUID;

public class PaymentNotFoundException extends BusinessException {

    public PaymentNotFoundException(UUID id) {
        super(ErrorCode.PAYMENT_NOT_FOUND, "Payment transaction not found: " + id);
    }
}
