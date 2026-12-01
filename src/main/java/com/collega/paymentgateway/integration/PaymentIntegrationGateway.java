package com.collega.paymentgateway.integration;

import com.collega.paymentgateway.integration.biller.BillerClient;
import com.collega.paymentgateway.integration.biller.dto.BillerRequest;
import com.collega.paymentgateway.integration.biller.dto.BillerResponse;
import com.collega.paymentgateway.integration.corebank.CoreBankClient;
import com.collega.paymentgateway.integration.corebank.dto.DebitRequest;
import com.collega.paymentgateway.integration.corebank.dto.DebitResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;

@Component
public class PaymentIntegrationGateway {

    private final CoreBankClient coreBankClient;
    private final BillerClient billerClient;

    public PaymentIntegrationGateway(CoreBankClient coreBankClient, BillerClient billerClient) {
        this.coreBankClient = coreBankClient;
        this.billerClient = billerClient;
    }

    @CircuitBreaker(name = "corebank")
    @Retry(name = "corebank")
    public DebitResponse debit(DebitRequest request) {
        return coreBankClient.debit(request);
    }

    @CircuitBreaker(name = "biller")
    @Retry(name = "biller")
    public BillerResponse pay(BillerRequest request) {
        return billerClient.pay(request);
    }
}
