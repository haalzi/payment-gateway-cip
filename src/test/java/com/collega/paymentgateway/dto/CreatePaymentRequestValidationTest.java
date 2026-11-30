package com.collega.paymentgateway.dto;

import com.collega.paymentgateway.entity.Channel;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CreatePaymentRequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    private CreatePaymentRequest validRequest() {
        return new CreatePaymentRequest(
                "INV-12345",
                Channel.MOBILE_BANKING,
                new BigDecimal("250000"),
                "IDR",
                "VIRTUAL_ACCOUNT",
                "1234567890"
        );
    }

    @Test
    void acceptsValidRequest() {
        assertThat(validator.validate(validRequest())).isEmpty();
    }

    @Test
    void acceptsRequestWithoutCurrencyAndAccount() {
        CreatePaymentRequest request = new CreatePaymentRequest(
                "INV-12345", Channel.ATM, new BigDecimal("1000"), null, "VA", null);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void rejectsMissingOrderId() {
        CreatePaymentRequest request = new CreatePaymentRequest(
                "  ", Channel.MOBILE_BANKING, new BigDecimal("250000"), "IDR", "VA", null);

        Set<ConstraintViolation<CreatePaymentRequest>> violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString()).isEqualTo("orderId");
    }

    @Test
    void rejectsMissingChannel() {
        CreatePaymentRequest request = new CreatePaymentRequest(
                "INV-12345", null, new BigDecimal("250000"), "IDR", "VA", null);

        assertThat(validator.validate(request))
                .singleElement()
                .extracting(v -> v.getPropertyPath().toString())
                .isEqualTo("channel");
    }

    @Test
    void rejectsNonPositiveAmount() {
        CreatePaymentRequest request = new CreatePaymentRequest(
                "INV-12345", Channel.MOBILE_BANKING, BigDecimal.ZERO, "IDR", "VA", null);

        assertThat(validator.validate(request))
                .singleElement()
                .extracting(v -> v.getPropertyPath().toString())
                .isEqualTo("amount");
    }

    @Test
    void rejectsMissingPaymentMethod() {
        CreatePaymentRequest request = new CreatePaymentRequest(
                "INV-12345", Channel.MOBILE_BANKING, new BigDecimal("250000"), "IDR", "", null);

        assertThat(validator.validate(request))
                .singleElement()
                .extracting(v -> v.getPropertyPath().toString())
                .isEqualTo("paymentMethod");
    }

    @Test
    void rejectsCurrencyWithWrongLength() {
        CreatePaymentRequest request = new CreatePaymentRequest(
                "INV-12345", Channel.MOBILE_BANKING, new BigDecimal("250000"), "RUPIAH", "VA", null);

        assertThat(validator.validate(request))
                .singleElement()
                .extracting(v -> v.getPropertyPath().toString())
                .isEqualTo("currency");
    }
}
