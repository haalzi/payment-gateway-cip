package com.collega.paymentgateway.event;

import com.collega.paymentgateway.entity.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpPaymentEventPublisher implements PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(NoOpPaymentEventPublisher.class);

    @Override
    public void publish(Transaction transaction) {
        log.debug("Kafka publishing disabled; skipping event for transaction {}", transaction.getId());
    }
}
