package com.collega.paymentgateway.service;

import com.collega.paymentgateway.dto.CreatePaymentRequest;
import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.entity.Channel;
import com.collega.paymentgateway.entity.TransactionStatus;
import com.collega.paymentgateway.repository.TransactionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("local")
@TestPropertySource(properties = {
        "server.port=18091",
        "app.corebank.url=http://localhost:18091",
        "app.biller.url=http://localhost:18091",
        "app.security.jwt.private-key-location=classpath:keys/test-jwt-private.pem",
        "app.security.jwt.public-key-location=classpath:keys/test-jwt-public.pem"
})
class PaymentFlowIntegrationTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private TransactionRepository transactionRepository;

    @AfterEach
    void cleanUp() {
        transactionRepository.deleteAll();
    }

    @Test
    void completesPaymentAndPersistsSuccessWithBothReferences() {
        PaymentResponse response = paymentService.createPayment(
                new CreatePaymentRequest("FLOW-OK-1", Channel.MOBILE_BANKING,
                        new BigDecimal("250000"), "IDR", "VIRTUAL_ACCOUNT", "1234567890"),
                null);

        assertThat(response.status()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(response.corebankReference()).startsWith("CB");
        assertThat(response.billerReference()).startsWith("BILLER");

        assertThat(transactionRepository.findByOrderId("FLOW-OK-1"))
                .get()
                .extracting(transaction -> transaction.getStatus())
                .isEqualTo(TransactionStatus.SUCCESS);
    }

    @Test
    void stopsAtCoreBankWhenBalanceIsInsufficient() {
        PaymentResponse response = paymentService.createPayment(
                new CreatePaymentRequest("FLOW-BALANCE-1", Channel.ATM,
                        new BigDecimal("250000"), "IDR", "VIRTUAL_ACCOUNT", "0001234567"),
                null);

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.message()).isEqualTo("Insufficient balance");
        assertThat(response.billerReference()).isNull();
    }

    @Test
    void marksFailedWhenBillerRejectsButKeepsCoreBankReference() {
        PaymentResponse response = paymentService.createPayment(
                new CreatePaymentRequest("FLOW-FAIL-BILLER", Channel.INTERNET_BANKING,
                        new BigDecimal("250000"), "IDR", "VA", "1234567890"),
                null);

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.message()).isEqualTo("Biller payment failed");
        assertThat(response.corebankReference()).startsWith("CB");
        assertThat(response.billerReference()).isNull();

        assertThat(transactionRepository.findByOrderId("FLOW-FAIL-BILLER"))
                .get()
                .satisfies(stored -> {
                    assertThat(stored.getCorebankReference()).startsWith("CB");
                    assertThat(stored.getBillerReference()).isNull();
                });
    }

    @Test
    void returnsExistingTransactionForRepeatedOrderId() {
        CreatePaymentRequest request = new CreatePaymentRequest("FLOW-DUPLICATE", Channel.ATM,
                new BigDecimal("5000"), "IDR", "VA", "1234567890");

        PaymentResponse first = paymentService.createPayment(request, null);
        PaymentResponse second = paymentService.createPayment(request, null);

        assertThat(second.transactionId()).isEqualTo(first.transactionId());
        assertThat(transactionRepository.count()).isEqualTo(1);
    }

    @Test
    void defaultsCurrencyToIdrWhenOmitted() {
        paymentService.createPayment(
                new CreatePaymentRequest("FLOW-CURRENCY", Channel.ATM,
                        new BigDecimal("5000"), null, "VA", "1234567890"),
                null);

        assertThat(transactionRepository.findByOrderId("FLOW-CURRENCY"))
                .get()
                .extracting(transaction -> transaction.getCurrency())
                .isEqualTo("IDR");
    }
}
