package com.collega.paymentgateway.repository;

import com.collega.paymentgateway.entity.Channel;
import com.collega.paymentgateway.entity.Transaction;
import com.collega.paymentgateway.entity.TransactionStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class TransactionRepositoryTest {

    @Autowired
    private TransactionRepository transactionRepository;

    private Transaction newTransaction(String orderId) {
        Transaction transaction = new Transaction();
        transaction.setOrderId(orderId);
        transaction.setChannel(Channel.MOBILE_BANKING);
        transaction.setAmount(new BigDecimal("250000.00"));
        transaction.setAccount("1234567890");
        transaction.setPaymentMethod("VIRTUAL_ACCOUNT");
        return transaction;
    }

    @Test
    void savesAndLoadsTransactionWithGeneratedFields() {
        Transaction saved = transactionRepository.saveAndFlush(newTransaction("INV-12345"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getCurrency()).isEqualTo("IDR");
        assertThat(saved.getStatus()).isEqualTo(TransactionStatus.PENDING);

        Optional<Transaction> found = transactionRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getOrderId()).isEqualTo("INV-12345");
        assertThat(found.get().getChannel()).isEqualTo(Channel.MOBILE_BANKING);
        assertThat(found.get().getAmount()).isEqualByComparingTo("250000.00");
    }

    @Test
    void findsByOrderId() {
        transactionRepository.save(newTransaction("INV-LOOKUP"));

        assertThat(transactionRepository.findByOrderId("INV-LOOKUP")).isPresent();
        assertThat(transactionRepository.findByOrderId("INV-UNKNOWN")).isEmpty();
    }

    @Test
    void rejectsDuplicateOrderId() {
        transactionRepository.saveAndFlush(newTransaction("INV-DUPLICATE"));

        assertThatThrownBy(() -> transactionRepository.saveAndFlush(newTransaction("INV-DUPLICATE")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void loadsTransactionWithPessimisticWriteLock() {
        Transaction saved = transactionRepository.saveAndFlush(newTransaction("INV-LOCK"));

        Optional<Transaction> locked = transactionRepository.findByIdForUpdate(saved.getId());

        assertThat(locked).isPresent();
        assertThat(locked.get().getOrderId()).isEqualTo("INV-LOCK");
    }
}
