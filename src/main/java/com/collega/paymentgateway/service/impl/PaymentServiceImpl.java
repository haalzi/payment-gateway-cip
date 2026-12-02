package com.collega.paymentgateway.service.impl;

import com.collega.paymentgateway.dto.CreatePaymentRequest;
import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.entity.Transaction;
import com.collega.paymentgateway.entity.TransactionStatus;
import com.collega.paymentgateway.event.PaymentEventPublisher;
import com.collega.paymentgateway.exception.BusinessException;
import com.collega.paymentgateway.exception.ErrorCode;
import com.collega.paymentgateway.exception.IntegrationException;
import com.collega.paymentgateway.exception.PaymentNotFoundException;
import com.collega.paymentgateway.integration.PaymentIntegrationGateway;
import com.collega.paymentgateway.integration.biller.dto.BillerRequest;
import com.collega.paymentgateway.integration.biller.dto.BillerResponse;
import com.collega.paymentgateway.integration.corebank.dto.DebitRequest;
import com.collega.paymentgateway.integration.corebank.dto.DebitResponse;
import com.collega.paymentgateway.mapper.TransactionMapper;
import com.collega.paymentgateway.repository.TransactionRepository;
import com.collega.paymentgateway.service.PaymentService;
import com.collega.paymentgateway.service.TransactionWriter;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);

    private static final String DEFAULT_CURRENCY = "IDR";
    private static final String INSUFFICIENT_BALANCE = "Insufficient balance";
    private static final String BILLER_FAILED = "Biller payment failed";

    private final TransactionRepository transactionRepository;
    private final TransactionWriter transactionWriter;
    private final PaymentIntegrationGateway integrationGateway;
    private final TransactionMapper transactionMapper;
    private final PaymentEventPublisher eventPublisher;

    public PaymentServiceImpl(TransactionRepository transactionRepository,
                              TransactionWriter transactionWriter,
                              PaymentIntegrationGateway integrationGateway,
                              TransactionMapper transactionMapper,
                              PaymentEventPublisher eventPublisher) {
        this.transactionRepository = transactionRepository;
        this.transactionWriter = transactionWriter;
        this.integrationGateway = integrationGateway;
        this.transactionMapper = transactionMapper;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public PaymentResponse createPayment(CreatePaymentRequest request, String authenticatedAccount) {
        Transaction existing = transactionRepository.findByOrderId(request.orderId()).orElse(null);
        if (existing != null) {
            log.info("Duplicate orderId {} resolved to existing transaction {}", request.orderId(), existing.getId());
            return transactionMapper.toResponse(existing);
        }

        String account = resolveAccount(request, authenticatedAccount);
        Transaction pending = transactionWriter.createPending(buildTransaction(request, account));
        log.info("Created transaction {} for orderId {} with status PENDING", pending.getId(), pending.getOrderId());

        DebitResponse debitResponse = debit(pending);
        if (!isSuccessful(debitResponse)) {
            return finalise(pending, TransactionStatus.FAILED, null, null, INSUFFICIENT_BALANCE);
        }

        BillerResponse billerResponse = payBiller(pending);
        if (!isSuccessful(billerResponse)) {
            return finalise(pending, TransactionStatus.FAILED,
                    debitResponse.corebankReference(), null, BILLER_FAILED);
        }

        return finalise(pending, TransactionStatus.SUCCESS,
                debitResponse.corebankReference(), billerResponse.billerReference(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPayment(UUID id) {
        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));
        return transactionMapper.toResponse(transaction);
    }

    private String resolveAccount(CreatePaymentRequest request, String authenticatedAccount) {
        String account = request.account() != null && !request.account().isBlank()
                ? request.account()
                : authenticatedAccount;

        if (account == null || account.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "Account is required either in the request or in the access token");
        }
        return account;
    }

    private Transaction buildTransaction(CreatePaymentRequest request, String account) {
        Transaction transaction = new Transaction();
        transaction.setOrderId(request.orderId());
        transaction.setChannel(request.channel());
        transaction.setAmount(request.amount());
        transaction.setAccount(account);
        transaction.setCurrency(request.currency() != null && !request.currency().isBlank()
                ? request.currency().toUpperCase()
                : DEFAULT_CURRENCY);
        transaction.setPaymentMethod(request.paymentMethod());
        return transaction;
    }

    private DebitResponse debit(Transaction transaction) {
        try {
            DebitResponse response = integrationGateway.debit(
                    new DebitRequest(transaction.getAccount(), transaction.getAmount()));
            log.info("Core banking debit for orderId {} responded with status {}",
                    transaction.getOrderId(), response != null ? response.status() : null);
            return response;
        } catch (CallNotPermittedException exception) {
            log.warn("Core banking circuit breaker is open for orderId {}", transaction.getOrderId());
            return null;
        } catch (IntegrationException | FeignException exception) {
            log.warn("Core banking debit failed for orderId {}: {}", transaction.getOrderId(),
                    exception.getMessage());
            return null;
        }
    }

    private BillerResponse payBiller(Transaction transaction) {
        try {
            BillerResponse response = integrationGateway.pay(new BillerRequest(
                    transaction.getOrderId(),
                    transaction.getAmount(),
                    transaction.getPaymentMethod()));
            log.info("Biller payment for orderId {} responded with status {}",
                    transaction.getOrderId(), response != null ? response.status() : null);
            return response;
        } catch (CallNotPermittedException exception) {
            log.warn("Biller circuit breaker is open for orderId {}", transaction.getOrderId());
            return null;
        } catch (IntegrationException | FeignException exception) {
            log.warn("Biller payment failed for orderId {}: {}", transaction.getOrderId(),
                    exception.getMessage());
            return null;
        }
    }

    private boolean isSuccessful(DebitResponse response) {
        return response != null
                && "SUCCESS".equalsIgnoreCase(response.status())
                && response.corebankReference() != null;
    }

    private boolean isSuccessful(BillerResponse response) {
        return response != null
                && "SUCCESS".equalsIgnoreCase(response.status())
                && response.billerReference() != null;
    }

    private PaymentResponse finalise(Transaction transaction,
                                     TransactionStatus status,
                                     String corebankReference,
                                     String billerReference,
                                     String message) {
        Transaction updated = transactionWriter.finalise(
                transaction.getId(), status, corebankReference, billerReference);
        log.info("Transaction {} for orderId {} finalised with status {}", updated.getId(),
                updated.getOrderId(), updated.getStatus());

        eventPublisher.publish(updated);

        return transactionMapper.toResponse(updated, message);
    }
}
