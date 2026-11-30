package com.collega.paymentgateway.dto;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
