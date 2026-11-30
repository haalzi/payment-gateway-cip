package com.collega.paymentgateway.mapper;

import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.entity.Channel;
import com.collega.paymentgateway.entity.Transaction;
import com.collega.paymentgateway.entity.TransactionStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionMapperTest {

    private final TransactionMapper mapper = new TransactionMapper();

    private Transaction transaction(TransactionStatus status) {
        Transaction transaction = new Transaction();
        transaction.setId(UUID.fromString("11111111-2222-3333-4444-555555555555"));
        transaction.setOrderId("INV-12345");
        transaction.setChannel(Channel.MOBILE_BANKING);
        transaction.setAmount(new BigDecimal("250000.00"));
        transaction.setAccount("1234567890");
        transaction.setPaymentMethod("VIRTUAL_ACCOUNT");
        transaction.setStatus(status);
        return transaction;
    }

    @Test
    void mapsSuccessfulTransactionToResponse() {
        Transaction transaction = transaction(TransactionStatus.SUCCESS);
        transaction.setCorebankReference("CB123456789");
        transaction.setBillerReference("BILLER987654321");

        PaymentResponse response = mapper.toResponse(transaction);

        assertThat(response.transactionId()).isEqualTo("11111111-2222-3333-4444-555555555555");
        assertThat(response.orderId()).isEqualTo("INV-12345");
        assertThat(response.status()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(response.corebankReference()).isEqualTo("CB123456789");
        assertThat(response.billerReference()).isEqualTo("BILLER987654321");
        assertThat(response.message()).isNull();
    }

    @Test
    void mapsFailedTransactionWithMessage() {
        Transaction transaction = transaction(TransactionStatus.FAILED);

        PaymentResponse response = mapper.toResponse(transaction, "Insufficient balance");

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.message()).isEqualTo("Insufficient balance");
        assertThat(response.corebankReference()).isNull();
        assertThat(response.billerReference()).isNull();
    }

    @Test
    void handlesTransactionWithoutId() {
        Transaction transaction = transaction(TransactionStatus.PENDING);
        transaction.setId(null);

        PaymentResponse response = mapper.toResponse(transaction);

        assertThat(response.transactionId()).isNull();
        assertThat(response.status()).isEqualTo(TransactionStatus.PENDING);
    }
}
