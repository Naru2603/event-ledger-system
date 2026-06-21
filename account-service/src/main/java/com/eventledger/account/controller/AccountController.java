package com.eventledger.account.controller;

import com.eventledger.account.dto.AccountDetailsResponse;
import com.eventledger.account.dto.AccountBalanceResponse;
import com.eventledger.account.dto.TransactionRequest;
import com.eventledger.account.dto.TransactionResponse;
import com.eventledger.account.service.TransactionService;
import com.eventledger.account.util.TraceIdHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@Slf4j
@RestController
@RequestMapping("/accounts")
public class AccountController {
    private final TransactionService transactionService;

    public AccountController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/{accountId}/transactions")
    public ResponseEntity<TransactionResponse> applyTransaction(
            @PathVariable String accountId,
            @RequestBody TransactionRequest request) {
        String traceId = TraceIdHolder.getTraceId();
        
        if (accountId == null || accountId.isBlank()) {
            log.warn("Null or blank accountId in path with traceId: {}", traceId);
            throw new IllegalArgumentException("Account ID cannot be null or blank");
        }
        
        if (request == null) {
            log.warn("Null transaction request body with traceId: {}", traceId);
            throw new IllegalArgumentException("Transaction request cannot be null");
        }
        
        log.info("POST /accounts/{}/transactions request received with traceId: {}", accountId, traceId);
        return ResponseEntity.ok(transactionService.applyTransaction(accountId, request));
    }

    @GetMapping("/{accountId}/balance")
    public ResponseEntity<AccountBalanceResponse> getBalance(@PathVariable String accountId) {
        String traceId = TraceIdHolder.getTraceId();
        log.info("GET /accounts/{}/balance request received with traceId: {}", accountId, traceId);
        BigDecimal balance = transactionService.getBalance(accountId);
        return ResponseEntity.ok(new AccountBalanceResponse(accountId, balance));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountDetailsResponse> getAccountDetails(@PathVariable String accountId) {
        String traceId = TraceIdHolder.getTraceId();
        log.info("GET /accounts/{} request received with traceId: {}", accountId, traceId);
        return ResponseEntity.ok(transactionService.getAccountDetails(accountId));
    }
}
