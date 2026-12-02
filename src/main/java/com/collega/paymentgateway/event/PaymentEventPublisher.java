package com.collega.paymentgateway.event;

import com.collega.paymentgateway.entity.Transaction;

public interface PaymentEventPublisher {

    void publish(Transaction transaction);
}
