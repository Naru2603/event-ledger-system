package com.eventledger.account;

import com.eventledger.account.dto.TransactionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Account Service Integration Tests")
class AccountServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Should apply credit transaction successfully")
    void testApplyCreditTransaction() throws Exception {
        String accountId = "acct-credit-001";

        TransactionRequest request = new TransactionRequest(
                "evt-credit-001",
                "CREDIT",
                new BigDecimal("500.00"),
                Instant.now()
        );

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.balance").value(500.00));
    }

    @Test
    @DisplayName("Should apply debit transaction successfully")
    void testApplyDebitTransaction() throws Exception {
        String accountId = "acct-debit-001";

        // First credit
        TransactionRequest creditRequest = new TransactionRequest(
                "evt-credit-002",
                "CREDIT",
                new BigDecimal("1000.00"),
                Instant.now()
        );

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(creditRequest)))
                .andExpect(status().isOk());

        // Then debit
        TransactionRequest debitRequest = new TransactionRequest(
                "evt-debit-001",
                "DEBIT",
                new BigDecimal("300.00"),
                Instant.now()
        );

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(debitRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(700.00));
    }

    @Test
    @DisplayName("Should get account balance")
    void testGetAccountBalance() throws Exception {
        String accountId = "acct-balance-001";

        TransactionRequest request = new TransactionRequest(
                "evt-balance-001",
                "CREDIT",
                new BigDecimal("750.50"),
                Instant.now()
        );

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/accounts/" + accountId + "/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(accountId))
                .andExpect(jsonPath("$.balance").value(750.50));
    }

    @Test
    @DisplayName("Should return 404 for non-existent account balance")
    void testGetNonExistentAccountBalance() throws Exception {
        mockMvc.perform(get("/accounts/non-existent/balance"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should handle duplicate transactions correctly")
    void testDuplicateTransactionIdempotency() throws Exception {
        String accountId = "acct-dup-txn-001";
        String eventId = "evt-dup-txn-001";

        TransactionRequest request = new TransactionRequest(
                eventId,
                "CREDIT",
                new BigDecimal("200.00"),
                Instant.now()
        );

        // First transaction
        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(200.00));

        // Second transaction with same eventId
        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Duplicate transaction already processed"))
                .andExpect(jsonPath("$.balance").value(200.00));
    }

    @Test
    @DisplayName("Should get account details")
    void testGetAccountDetails() throws Exception {
        String accountId = "acct-details-001";

        TransactionRequest request = new TransactionRequest(
                "evt-details-001",
                "CREDIT",
                new BigDecimal("1500.00"),
                Instant.now()
        );

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/accounts/" + accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(accountId))
                .andExpect(jsonPath("$.balance").value(1500.00));
    }

    @Test
    @DisplayName("Should check account service health")
    void testHealthCheck() throws Exception {
        mockMvc.perform(get("/accounts/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
