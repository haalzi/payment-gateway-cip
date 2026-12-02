package com.collega.paymentgateway.event;

import com.collega.paymentgateway.dto.CreatePaymentRequest;
import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.entity.Channel;
import com.collega.paymentgateway.entity.TransactionStatus;
import com.collega.paymentgateway.repository.TransactionRepository;
import com.collega.paymentgateway.service.PaymentService;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("local")
@EmbeddedKafka(partitions = 1, topics = "payment.transaction.events",
        bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@TestPropertySource(properties = {
        "server.port=18095",
        "app.corebank.url=http://localhost:18095",
        "app.biller.url=http://localhost:18095",
        "app.kafka.enabled=true",
        "app.kafka.topic.payment-event=payment.transaction.events",
        "app.security.jwt.private-key-location=classpath:keys/test-jwt-private.pem",
        "app.security.jwt.public-key-location=classpath:keys/test-jwt-public.pem"
})
class KafkaPaymentEventIntegrationTest {

    private static final String TOPIC = "payment.transaction.events";

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private EmbeddedKafkaBroker broker;

    private final JsonMapper jsonMapper = new JsonMapper();

    @AfterEach
    void cleanUp() {
        transactionRepository.deleteAll();
    }

    private Consumer<String, String> consumer() {
        Map<String, Object> props = KafkaTestUtils.consumerProps(
                "test-" + UUID.randomUUID(), "false", broker);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        Consumer<String, String> consumer =
                new DefaultKafkaConsumerFactory<String, String>(props).createConsumer();
        broker.consumeFromAnEmbeddedTopic(consumer, TOPIC);
        return consumer;
    }

    private ConsumerRecord<String, String> awaitRecord(Consumer<String, String> consumer, String key) {
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                if (key.equals(record.key())) {
                    return record;
                }
            }
        }
        throw new IllegalStateException("No event with key " + key + " published to " + TOPIC);
    }

    @Test
    void publishesSuccessEventToBroker() {
        Consumer<String, String> consumer = consumer();
        try {
            PaymentResponse response = paymentService.createPayment(
                    new CreatePaymentRequest("KAFKA-IT-OK", Channel.MOBILE_BANKING,
                            new BigDecimal("250000"), "IDR", "VIRTUAL_ACCOUNT", "1234567890"),
                    null);

            assertThat(response.status()).isEqualTo(TransactionStatus.SUCCESS);

            ConsumerRecord<String, String> record = awaitRecord(consumer, "KAFKA-IT-OK");

            assertThat(record.topic()).isEqualTo(TOPIC);

            JsonNode event = jsonMapper.readTree(record.value());
            assertThat(event.get("orderId").asText()).isEqualTo("KAFKA-IT-OK");
            assertThat(event.get("status").asText()).isEqualTo("SUCCESS");
            assertThat(event.get("corebankReference").asText()).startsWith("CB");
            assertThat(event.get("billerReference").asText()).startsWith("BILLER");
        } finally {
            consumer.close();
        }
    }

    @Test
    void publishesFailedEventToBroker() {
        Consumer<String, String> consumer = consumer();
        try {
            PaymentResponse response = paymentService.createPayment(
                    new CreatePaymentRequest("KAFKA-IT-FAIL", Channel.ATM,
                            new BigDecimal("250000"), "IDR", "VA", "0001234567"),
                    null);

            assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);

            ConsumerRecord<String, String> record = awaitRecord(consumer, "KAFKA-IT-FAIL");

            JsonNode event = jsonMapper.readTree(record.value());
            assertThat(event.get("status").asText()).isEqualTo("FAILED");
            assertThat(event.get("corebankReference").isNull()).isTrue();
        } finally {
            consumer.close();
        }
    }
}
