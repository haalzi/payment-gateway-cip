package com.collega.paymentgateway.service;

import com.collega.paymentgateway.dto.CreatePaymentRequest;
import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.entity.Channel;
import com.collega.paymentgateway.entity.Transaction;
import com.collega.paymentgateway.entity.TransactionStatus;
import com.collega.paymentgateway.event.PaymentEventPublisher;
import com.collega.paymentgateway.exception.BusinessException;
import com.collega.paymentgateway.exception.ErrorCode;
import com.collega.paymentgateway.exception.IntegrationException;
import com.collega.paymentgateway.exception.PaymentNotFoundException;
import com.collega.paymentgateway.integration.PaymentIntegrationGateway;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import com.collega.paymentgateway.integration.biller.dto.BillerResponse;
import com.collega.paymentgateway.integration.corebank.dto.DebitResponse;
import com.collega.paymentgateway.mapper.TransactionMapper;
import com.collega.paymentgateway.repository.TransactionRepository;
import com.collega.paymentgateway.service.impl.PaymentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final UUID TRANSACTION_ID = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionWriter transactionWriter;

    @Mock
    private PaymentIntegrationGateway integrationGateway;

    @Mock
    private PaymentEventPublisher eventPublisher;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentServiceImpl(
                transactionRepository, transactionWriter, integrationGateway,
                new TransactionMapper(), eventPublisher);
    }

    private CreatePaymentRequest request(String orderId) {
        return new CreatePaymentRequest(
                orderId, Channel.MOBILE_BANKING, new BigDecimal("250000"), "IDR", "VIRTUAL_ACCOUNT", "1234567890");
    }

    private Transaction transaction(String orderId, TransactionStatus status) {
        Transaction transaction = new Transaction();
        transaction.setId(TRANSACTION_ID);
        transaction.setOrderId(orderId);
        transaction.setChannel(Channel.MOBILE_BANKING);
        transaction.setAmount(new BigDecimal("250000"));
        transaction.setAccount("1234567890");
        transaction.setCurrency("IDR");
        transaction.setPaymentMethod("VIRTUAL_ACCOUNT");
        transaction.setStatus(status);
        return transaction;
    }

    private Transaction stubPending(String orderId) {
        Transaction pending = transaction(orderId, TransactionStatus.PENDING);
        when(transactionRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(transactionWriter.createPending(any(Transaction.class))).thenReturn(pending);
        return pending;
    }

    @Test
    void marksTransactionSuccessWhenBothIntegrationsSucceed() {
        Transaction pending = stubPending("INV-1");
        when(integrationGateway.debit(any())).thenReturn(new DebitResponse("CB123", "SUCCESS"));
        when(integrationGateway.pay(any())).thenReturn(new BillerResponse("BILL999", "SUCCESS"));
        when(transactionWriter.finalise(TRANSACTION_ID, TransactionStatus.SUCCESS, "CB123", "BILL999"))
                .thenReturn(transaction("INV-1", TransactionStatus.SUCCESS));

        PaymentResponse response = paymentService.createPayment(request("INV-1"), null);

        assertThat(response.status()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(response.message()).isNull();
        verify(integrationGateway).pay(any());
        assertThat(pending.getStatus()).isEqualTo(TransactionStatus.PENDING);
    }

    @Test
    void marksFailedAndSkipsBillerWhenBalanceIsInsufficient() {
        stubPending("INV-2");
        when(integrationGateway.debit(any()))
                .thenThrow(new IntegrationException(ErrorCode.COREBANK_REJECTED, "rejected"));
        when(transactionWriter.finalise(TRANSACTION_ID, TransactionStatus.FAILED, null, null))
                .thenReturn(transaction("INV-2", TransactionStatus.FAILED));

        PaymentResponse response = paymentService.createPayment(request("INV-2"), null);

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.message()).isEqualTo("Insufficient balance");
        verify(integrationGateway, never()).pay(any());
    }

    @Test
    void marksFailedWhenCoreBankIsUnavailable() {
        stubPending("INV-3");
        when(integrationGateway.debit(any()))
                .thenThrow(new IntegrationException(ErrorCode.COREBANK_UNAVAILABLE, "down"));
        when(transactionWriter.finalise(TRANSACTION_ID, TransactionStatus.FAILED, null, null))
                .thenReturn(transaction("INV-3", TransactionStatus.FAILED));

        PaymentResponse response = paymentService.createPayment(request("INV-3"), null);

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.message()).isEqualTo("Insufficient balance");
    }

    @Test
    void marksFailedWhenBillerRejectsPaymentButKeepsCoreBankReference() {
        stubPending("INV-4");
        when(integrationGateway.debit(any())).thenReturn(new DebitResponse("CB123", "SUCCESS"));
        when(integrationGateway.pay(any()))
                .thenThrow(new IntegrationException(ErrorCode.BILLER_REJECTED, "rejected"));
        when(transactionWriter.finalise(TRANSACTION_ID, TransactionStatus.FAILED, "CB123", null))
                .thenReturn(transaction("INV-4", TransactionStatus.FAILED));

        PaymentResponse response = paymentService.createPayment(request("INV-4"), null);

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.message()).isEqualTo("Biller payment failed");
        verify(transactionWriter).finalise(TRANSACTION_ID, TransactionStatus.FAILED, "CB123", null);
    }

    @Test
    void persistsPendingRecordBeforeCallingCoreBank() {
        stubPending("INV-5");
        when(integrationGateway.debit(any())).thenReturn(new DebitResponse("CB123", "SUCCESS"));
        when(integrationGateway.pay(any())).thenReturn(new BillerResponse("BILL999", "SUCCESS"));
        when(transactionWriter.finalise(any(), any(), any(), any()))
                .thenReturn(transaction("INV-5", TransactionStatus.SUCCESS));

        paymentService.createPayment(request("INV-5"), null);

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionWriter).createPending(captor.capture());
        assertThat(captor.getValue().getOrderId()).isEqualTo("INV-5");
        assertThat(captor.getValue().getStatus()).isEqualTo(TransactionStatus.PENDING);
    }

    @Test
    void returnsExistingTransactionForDuplicateOrderId() {
        Transaction existing = transaction("INV-6", TransactionStatus.SUCCESS);
        existing.setCorebankReference("CB-OLD");
        when(transactionRepository.findByOrderId("INV-6")).thenReturn(Optional.of(existing));

        PaymentResponse response = paymentService.createPayment(request("INV-6"), null);

        assertThat(response.status()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(response.corebankReference()).isEqualTo("CB-OLD");
        verifyNoInteractions(transactionWriter, integrationGateway, eventPublisher);
    }

    @Test
    void usesAuthenticatedAccountAndDefaultsCurrencyWhenOmitted() {
        Transaction pending = transaction("INV-7", TransactionStatus.PENDING);
        when(transactionRepository.findByOrderId("INV-7")).thenReturn(Optional.empty());
        when(transactionWriter.createPending(any(Transaction.class))).thenReturn(pending);
        when(integrationGateway.debit(any())).thenReturn(new DebitResponse("CB123", "SUCCESS"));
        when(integrationGateway.pay(any())).thenReturn(new BillerResponse("BILL999", "SUCCESS"));
        when(transactionWriter.finalise(any(), any(), any(), any())).thenReturn(pending);

        CreatePaymentRequest withoutAccount = new CreatePaymentRequest(
                "INV-7", Channel.ATM, new BigDecimal("5000"), null, "VA", null);

        paymentService.createPayment(withoutAccount, "9876543210");

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionWriter).createPending(captor.capture());
        assertThat(captor.getValue().getAccount()).isEqualTo("9876543210");
        assertThat(captor.getValue().getCurrency()).isEqualTo("IDR");
    }

    @Test
    void rejectsPaymentWhenAccountCannotBeResolved() {
        when(transactionRepository.findByOrderId("INV-8")).thenReturn(Optional.empty());

        CreatePaymentRequest withoutAccount = new CreatePaymentRequest(
                "INV-8", Channel.ATM, new BigDecimal("5000"), "IDR", "VA", null);

        assertThatThrownBy(() -> paymentService.createPayment(withoutAccount, null))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verifyNoInteractions(transactionWriter);
    }

    @Test
    void marksFailedWhenCoreBankCircuitBreakerIsOpen() {
        stubPending("INV-12");
        when(integrationGateway.debit(any()))
                .thenThrow(CallNotPermittedException.createCallNotPermittedException(
                        io.github.resilience4j.circuitbreaker.CircuitBreaker.ofDefaults("corebank")));
        when(transactionWriter.finalise(TRANSACTION_ID, TransactionStatus.FAILED, null, null))
                .thenReturn(transaction("INV-12", TransactionStatus.FAILED));

        PaymentResponse response = paymentService.createPayment(request("INV-12"), null);

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.message()).isEqualTo("Insufficient balance");
        verify(integrationGateway, never()).pay(any());
    }

    @Test
    void publishesEventAfterFinalisingTransaction() {
        stubPending("INV-10");
        when(integrationGateway.debit(any())).thenReturn(new DebitResponse("CB123", "SUCCESS"));
        when(integrationGateway.pay(any())).thenReturn(new BillerResponse("BILL999", "SUCCESS"));
        Transaction finalised = transaction("INV-10", TransactionStatus.SUCCESS);
        when(transactionWriter.finalise(TRANSACTION_ID, TransactionStatus.SUCCESS, "CB123", "BILL999"))
                .thenReturn(finalised);

        paymentService.createPayment(request("INV-10"), null);

        verify(eventPublisher).publish(finalised);
    }

    @Test
    void doesNotPublishEventForDuplicateOrder() {
        Transaction existing = transaction("INV-11", TransactionStatus.SUCCESS);
        when(transactionRepository.findByOrderId("INV-11")).thenReturn(Optional.of(existing));

        paymentService.createPayment(request("INV-11"), null);

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void returnsStoredTransactionById() {
        when(transactionRepository.findById(TRANSACTION_ID))
                .thenReturn(Optional.of(transaction("INV-9", TransactionStatus.SUCCESS)));

        PaymentResponse response = paymentService.getPayment(TRANSACTION_ID);

        assertThat(response.transactionId()).isEqualTo(TRANSACTION_ID.toString());
        assertThat(response.orderId()).isEqualTo("INV-9");
    }

    @Test
    void throwsWhenTransactionIsMissing() {
        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getPayment(TRANSACTION_ID))
                .isInstanceOf(PaymentNotFoundException.class);
    }
}
