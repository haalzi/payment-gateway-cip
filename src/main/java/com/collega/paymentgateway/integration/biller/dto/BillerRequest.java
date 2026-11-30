package com.collega.paymentgateway.integration.biller.dto;

import java.math.BigDecimal;

public record BillerRequest(
        String orderId,
        BigDecimal amount,
        String paymentMethod
) {
}
