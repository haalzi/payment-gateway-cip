package com.collega.paymentgateway.integration;

import com.collega.paymentgateway.integration.biller.BillerClient;
import com.collega.paymentgateway.integration.biller.dto.BillerRequest;
import com.collega.paymentgateway.integration.corebank.CoreBankClient;
import com.collega.paymentgateway.integration.corebank.dto.DebitRequest;
import com.collega.paymentgateway.integration.corebank.dto.DebitResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import feign.Request;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "server.port=18094",
        "app.security.enabled=false",
        "resilience4j.circuitbreaker.instances.corebank.sliding-window-size=4",
        "resilience4j.circuitbreaker.instances.corebank.minimum-number-of-calls=4",
        "resilience4j.circuitbreaker.instances.corebank.failure-rate-threshold=50",
        "resilience4j.circuitbreaker.instances.corebank.wait-duration-in-open-state=60s",
        "resilience4j.retry.instances.corebank.max-attempts=3",
        "resilience4j.retry.instances.corebank.wait-duration=1ms"
})
class PaymentIntegrationGatewayTest {

    @Autowired
    private PaymentIntegrationGateway gateway;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @MockitoBean
    private CoreBankClient coreBankClient;

    @MockitoBean
    private BillerClient billerClient;

    private RetryableException transientFailure() {
        Request request = Request.create(
                Request.HttpMethod.POST, "http://corebank/api/corebank/debit",
                java.util.Map.of(), null, java.nio.charset.StandardCharsets.UTF_8, null);
        return new RetryableException(-1, "transient", Request.HttpMethod.POST, (Long) null, request);
    }

    private CircuitBreaker coreBankBreaker() {
        return circuitBreakerRegistry.circuitBreaker("corebank");
    }

    @BeforeEach
    void resetBreaker() {
        coreBankBreaker().reset();
    }

    @Test
    void retriesTransientFailuresBeforeSucceeding() {
        AtomicInteger attempts = new AtomicInteger();
        when(coreBankClient.debit(any())).thenAnswer(invocation -> {
            if (attempts.incrementAndGet() < 3) {
                throw transientFailure();
            }
            return new DebitResponse("CB-RETRY", "SUCCESS");
        });

        DebitResponse response = gateway.debit(new DebitRequest("1234567890", new BigDecimal("1000")));

        assertThat(response.corebankReference()).isEqualTo("CB-RETRY");
        assertThat(attempts.get()).isEqualTo(3);
    }

    @Test
    void opensCircuitAfterRepeatedFailuresAndRejectsFurtherCalls() {
        when(coreBankClient.debit(any())).thenThrow(transientFailure());

        boolean rejectedWhileOpen = false;
        for (int attempt = 0; attempt < 10 && !rejectedWhileOpen; attempt++) {
            try {
                gateway.debit(new DebitRequest("1234567890", new BigDecimal("1000")));
            } catch (CallNotPermittedException exception) {
                rejectedWhileOpen = true;
            } catch (RetryableException ignored) {
            }
        }

        assertThat(rejectedWhileOpen).isTrue();
        assertThat(coreBankBreaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);

        assertThatThrownBy(() -> gateway.debit(new DebitRequest("1234567890", new BigDecimal("1000"))))
                .isInstanceOf(CallNotPermittedException.class);
    }
}
