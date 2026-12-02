package com.collega.paymentgateway.event;

import com.collega.paymentgateway.entity.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaPaymentEventPublisher implements PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaPaymentEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;

    public KafkaPaymentEventPublisher(KafkaTemplate<String, String> kafkaTemplate, JsonMapper jsonMapper, 
                                      @Value("${app.kafka.topic.payment-event}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
    }

    @Override
    public void publish(Transaction transaction) {
        PaymentEvent event = new PaymentEvent(
                transaction.getId(),
                transaction.getOrderId(),
                transaction.getChannel() != null ? transaction.getChannel().name() : null,
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getStatus() != null ? transaction.getStatus().name() : null,
                transaction.getCorebankReference(),
                transaction.getBillerReference(),
                Instant.now());

        String payload;
        try {
            payload = jsonMapper.writeValueAsString(event);
        } catch (JacksonException exception) {
            log.error("Unable to serialise payment event for orderId {}: {}",
                    transaction.getOrderId(), exception.getMessage());
            return;
        }

        try {
            kafkaTemplate.send(topic, transaction.getOrderId(), payload)
                    .whenComplete((result, failure) -> {
                        if (failure != null) {
                            log.error("Failed to publish payment event for orderId {}: {}",
                                    transaction.getOrderId(), failure.getMessage());
                        } else if (result != null) {
                            log.info("Published payment event for orderId {} to {} partition {} offset {}",
                                    transaction.getOrderId(),
                                    result.getRecordMetadata().topic(),
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset());
                        }
                    });
        } catch (RuntimeException exception) {
            log.error("Unexpected error publishing payment event for orderId {}: {}",
                    transaction.getOrderId(), exception.getMessage());
        }
    }
}
