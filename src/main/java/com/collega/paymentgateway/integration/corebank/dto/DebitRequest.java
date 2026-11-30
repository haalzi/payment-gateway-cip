package com.collega.paymentgateway.integration.corebank.dto;

import java.math.BigDecimal;

public record DebitRequest(
        String account,
        BigDecimal amount
) {
}
