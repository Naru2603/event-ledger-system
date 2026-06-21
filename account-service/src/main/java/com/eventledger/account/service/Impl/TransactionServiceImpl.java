package com.eventledger.account.service.Impl;

import com.eventledger.account.domain.Account;
import com.eventledger.account.domain.Transaction;
import com.eventledger.account.domain.TransactionType;
import com.eventledger.account.dto.TransactionRequest;
import com.eventledger.account.dto.TransactionResponse;
import com.eventledger.account.dto.AccountDetailsResponse;
import com.eventledger.account.exception.AccountNotFoundException;
import com.eventledger.account.exception.TransactionProcessingException;
import com.eventledger.account.repository.AccountRepository;
import com.eventledger.account.repository.TransactionRepository;
import com.eventledger.account.service.TransactionService;
import com.eventledger.account.util.TraceIdHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Slf4j
@Service
public class TransactionServiceImpl implements TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public TransactionServiceImpl(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Override
    @Transactional
    public TransactionResponse applyTransaction(
            String accountId,
            TransactionRequest request) {

        String traceId = TraceIdHolder.getTraceId();

        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("Account ID cannot be null or blank");
        }

        if (request == null) {
            throw new IllegalArgumentException("Transaction request cannot be null");
        }

        log.info(
                "Applying transaction for account: {} eventId: {} traceId: {}",
                accountId,
                request.eventId(),
                traceId);

        try {

            Optional<Transaction> existingTransaction =
                    transactionRepository.findByEventId(request.eventId());

            if (existingTransaction.isPresent()) {

                log.info("Duplicate transaction detected: {}", request.eventId());

                Account account = accountRepository.findByAccountId(accountId)
                        .orElseThrow(() ->
                                new AccountNotFoundException(
                                        "Account not found: " + accountId));

                return new TransactionResponse(
                        request.eventId(),
                        accountId,
                        account.getBalance(),
                        true,
                        "Duplicate transaction already processed");
            }

            Account account = accountRepository.findByAccountId(accountId)
                    .orElseGet(() -> {
                        Account newAccount = Account.builder()
                                .accountId(accountId)
                                .balance(BigDecimal.ZERO)
                                .build();

                        log.info("Creating new account: {}", accountId);
                        return accountRepository.save(newAccount);
                    });

            TransactionType type = TransactionType.valueOf(request.type());

            BigDecimal newBalance =
                    applyBalance(account, type, request.amount());

            Transaction transaction = Transaction.builder()
                    .accountId(accountId)
                    .eventId(request.eventId())
                    .type(type)
                    .amount(request.amount())
                    .eventTimestamp(request.eventTimestamp())
                    .processedAt(Instant.now())
                    .traceId(traceId)
                    .build();

            transactionRepository.save(transaction);

            account.setLastUpdated(Instant.now());
            accountRepository.save(account);

            log.info(
                    "Transaction applied successfully. Account: {} Balance: {}",
                    accountId,
                    newBalance);

            return new TransactionResponse(
                    request.eventId(),
                    accountId,
                    newBalance,
                    true,
                    "Transaction applied successfully");

        } catch (AccountNotFoundException ex) {

            throw ex;

        } catch (IllegalArgumentException ex) {

            throw new TransactionProcessingException(
                    "Invalid transaction type: " + ex.getMessage(),
                    ex);

        } catch (Exception ex) {

            throw new TransactionProcessingException(
                    "Failed to process transaction: " + ex.getMessage(),
                    ex);
        }
    }

    private BigDecimal applyBalance(
            Account account,
            TransactionType type,
            BigDecimal amount) {

        BigDecimal newBalance;

        if (TransactionType.CREDIT.equals(type)) {
            newBalance = account.getBalance().add(amount);
        } else {
            newBalance = account.getBalance().subtract(amount);
        }

        account.setBalance(newBalance);

        return newBalance;
    }

    @Override
    public BigDecimal getBalance(String accountId) {

        return accountRepository.findByAccountId(accountId)
                .map(Account::getBalance)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found: " + accountId));
    }

    @Override
    public AccountDetailsResponse getAccountDetails(String accountId) {

    String traceId = TraceIdHolder.getTraceId();

    log.info(
            "Getting account details for account: {} with traceId: {}",
            accountId,
            traceId);

    Account account = accountRepository.findByAccountId(accountId)
            .orElseThrow(() ->
                    new AccountNotFoundException(
                            "Account not found: " + accountId));

    var recentTransactions = transactionRepository
            .findTop10ByAccountIdOrderByEventTimestampDesc(accountId)
            .stream()
            .map(transaction ->
                    new AccountDetailsResponse.TransactionSummary(
                            transaction.getEventId(),
                            transaction.getType().name(),
                            transaction.getAmount(),
                            transaction.getEventTimestamp(),
                            transaction.getProcessedAt()
                    ))
            .toList();

    return new AccountDetailsResponse(
            account.getAccountId(),
            account.getBalance(),
            account.getCreatedAt(),
            account.getLastUpdated(),
            recentTransactions
    );
}
}