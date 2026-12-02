package com.collega.paymentgateway.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentEvent(
        UUID transactionId,
        String orderId,
        String channel,
        BigDecimal amount,
        String currency,
        String status,
        String corebankReference,
        String billerReference,
        Instant occurredAt
) {
}
