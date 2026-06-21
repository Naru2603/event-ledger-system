package com.eventledger.account.service;

import com.eventledger.account.domain.Account;
import com.eventledger.account.domain.Transaction;
import com.eventledger.account.domain.TransactionType;
import com.eventledger.account.dto.TransactionRequest;
import com.eventledger.account.exception.AccountNotFoundException;
import com.eventledger.account.repository.AccountRepository;
import com.eventledger.account.repository.TransactionRepository;
import com.eventledger.account.service.Impl.TransactionServiceImpl;
import com.eventledger.account.util.TraceIdHolder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionService Tests")
class TransactionServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private TransactionServiceImpl transactionService;

    @BeforeEach
    void setUp() {
        TraceIdHolder.setTraceId("test-trace-123");
    }

    @Test
    @DisplayName("Should apply CREDIT transaction successfully")
    void testApplyCreditTransaction() {

        String accountId = "acct-123";
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal creditAmount = new BigDecimal("50.00");

        Account account = Account.builder()
                .accountId(accountId)
                .balance(initialBalance)
                .build();

        when(accountRepository.findByAccountId(accountId))
                .thenReturn(Optional.of(account));

        when(transactionRepository.findByEventId("evt-001"))
                .thenReturn(Optional.empty());

        when(accountRepository.save(any(Account.class)))
                .thenReturn(account);

        TransactionRequest request = new TransactionRequest(
                "evt-001",
                "CREDIT",
                creditAmount,
                Instant.now()
        );

        var response = transactionService.applyTransaction(accountId, request);

        assertTrue(response.success());
        assertEquals(initialBalance.add(creditAmount), response.balance());
    }

    @Test
    @DisplayName("Should apply DEBIT transaction successfully")
    void testApplyDebitTransaction() {

        String accountId = "acct-123";
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal debitAmount = new BigDecimal("30.00");

        Account account = Account.builder()
                .accountId(accountId)
                .balance(initialBalance)
                .build();

        when(accountRepository.findByAccountId(accountId))
                .thenReturn(Optional.of(account));

        when(transactionRepository.findByEventId("evt-002"))
                .thenReturn(Optional.empty());

        when(accountRepository.save(any(Account.class)))
                .thenReturn(account);

        TransactionRequest request = new TransactionRequest(
                "evt-002",
                "DEBIT",
                debitAmount,
                Instant.now()
        );

        var response = transactionService.applyTransaction(accountId, request);

        assertTrue(response.success());
        assertEquals(initialBalance.subtract(debitAmount), response.balance());
    }

    @Test
    @DisplayName("Should handle duplicate transaction (idempotency)")
    void testDuplicateTransactionIdempotency() {

        String accountId = "acct-123";
        String eventId = "evt-003";
        BigDecimal balance = new BigDecimal("100.00");

        Account account = Account.builder()
                .accountId(accountId)
                .balance(balance)
                .build();

        Transaction existingTransaction = Transaction.builder()
                .eventId(eventId)
                .accountId(accountId)
                .type(TransactionType.CREDIT)
                .amount(new BigDecimal("50.00"))
                .eventTimestamp(Instant.now())
                .build();

        when(accountRepository.findByAccountId(accountId))
                .thenReturn(Optional.of(account));

        when(transactionRepository.findByEventId(eventId))
                .thenReturn(Optional.of(existingTransaction));

        TransactionRequest request = new TransactionRequest(
                eventId,
                "CREDIT",
                new BigDecimal("50.00"),
                Instant.now()
        );

        var response = transactionService.applyTransaction(accountId, request);

        assertTrue(response.success());
        assertEquals(
                "Duplicate transaction already processed",
                response.message()
        );
    }

    @Test
    @DisplayName("Should get balance for existing account")
    void testGetBalance() {

        String accountId = "acct-123";
        BigDecimal balance = new BigDecimal("250.75");

        Account account = Account.builder()
                .accountId(accountId)
                .balance(balance)
                .build();

        when(accountRepository.findByAccountId(accountId))
                .thenReturn(Optional.of(account));

        BigDecimal result = transactionService.getBalance(accountId);

        assertEquals(balance, result);
    }

    @Test
    @DisplayName("Should throw exception for non-existent account")
    void testGetBalanceForNonExistentAccount() {

        String accountId = "non-existent";

        when(accountRepository.findByAccountId(accountId))
                .thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> transactionService.getBalance(accountId)
        );
    }
}
