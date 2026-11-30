package com.collega.paymentgateway.dto;

import com.collega.paymentgateway.entity.Channel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreatePaymentRequest(

        @NotBlank
        @Size(max = 64)
        String orderId,

        @NotNull
        Channel channel,

        @NotNull
        @Positive
        BigDecimal amount,

        @Size(min = 3, max = 3)
        String currency,

        @NotBlank
        @Size(max = 30)
        String paymentMethod,

        @Size(max = 50)
        String account
) {
}
