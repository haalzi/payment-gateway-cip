package com.collega.paymentgateway.service;

import com.collega.paymentgateway.dto.CreatePaymentRequest;
import com.collega.paymentgateway.dto.PaymentResponse;

import java.util.UUID;

public interface PaymentService {

    PaymentResponse createPayment(CreatePaymentRequest request, String authenticatedAccount);

    PaymentResponse getPayment(UUID id);
}
