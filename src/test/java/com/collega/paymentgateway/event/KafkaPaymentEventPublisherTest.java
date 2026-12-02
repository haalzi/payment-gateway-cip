package com.collega.paymentgateway.event;

import com.collega.paymentgateway.entity.Channel;
import com.collega.paymentgateway.entity.Transaction;
import com.collega.paymentgateway.entity.TransactionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KafkaPaymentEventPublisherTest {

    private static final String TOPIC = "payment.transaction.events";

    private KafkaTemplate<String, String> kafkaTemplate;
    private KafkaPaymentEventPublisher publisher;
    private final JsonMapper jsonMapper = new JsonMapper();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        kafkaTemplate = mock(KafkaTemplate.class);
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        publisher = new KafkaPaymentEventPublisher(kafkaTemplate, jsonMapper, TOPIC);
    }

    private Transaction transaction(TransactionStatus status) {
        Transaction transaction = new Transaction();
        transaction.setId(UUID.fromString("11111111-2222-3333-4444-555555555555"));
        transaction.setOrderId("INV-12345");
        transaction.setChannel(Channel.MOBILE_BANKING);
        transaction.setAmount(new BigDecimal("250000.00"));
        transaction.setCurrency("IDR");
        transaction.setStatus(status);
        transaction.setCorebankReference("CB123456789");
        transaction.setBillerReference("BILLER987654321");
        return transaction;
    }

    @Test
    void publishesEventKeyedByOrderId() {
        publisher.publish(transaction(TransactionStatus.SUCCESS));

        verify(kafkaTemplate).send(eq(TOPIC), eq("INV-12345"), anyString());
    }

    @Test
    void eventPayloadContainsTransactionDetails() {
        publisher.publish(transaction(TransactionStatus.SUCCESS));

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq(TOPIC), eq("INV-12345"), payload.capture());

        JsonNode event = jsonMapper.readTree(payload.getValue());
        assertThat(event.get("orderId").asText()).isEqualTo("INV-12345");
        assertThat(event.get("status").asText()).isEqualTo("SUCCESS");
        assertThat(event.get("channel").asText()).isEqualTo("MOBILE_BANKING");
        assertThat(event.get("amount").asDouble()).isEqualTo(250000.00);
        assertThat(event.get("corebankReference").asText()).isEqualTo("CB123456789");
        assertThat(event.get("billerReference").asText()).isEqualTo("BILLER987654321");
        assertThat(event.get("occurredAt").asText()).isNotBlank();
    }

    @Test
    void publishesFailedEventWithoutReferences() {
        Transaction failed = transaction(TransactionStatus.FAILED);
        failed.setCorebankReference(null);
        failed.setBillerReference(null);

        publisher.publish(failed);

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq(TOPIC), eq("INV-12345"), payload.capture());

        JsonNode event = jsonMapper.readTree(payload.getValue());
        assertThat(event.get("status").asText()).isEqualTo("FAILED");
        assertThat(event.get("corebankReference").isNull()).isTrue();
    }
}
