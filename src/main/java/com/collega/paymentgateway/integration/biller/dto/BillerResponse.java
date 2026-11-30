package com.collega.paymentgateway.integration.biller.dto;

public record BillerResponse(
        String billerReference,
        String status
) {
}
