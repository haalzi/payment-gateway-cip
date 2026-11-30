package com.collega.paymentgateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(
        String issuer,
        long tokenTtlSeconds,
        String privateKeyLocation,
        String publicKeyLocation
) {
}
