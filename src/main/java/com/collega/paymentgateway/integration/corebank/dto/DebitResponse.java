package com.collega.paymentgateway.integration.corebank.dto;

public record DebitResponse(
        String corebankReference,
        String status
) {
}
