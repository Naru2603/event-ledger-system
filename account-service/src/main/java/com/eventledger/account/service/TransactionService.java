package com.eventledger.account.service;

import com.eventledger.account.dto.AccountDetailsResponse;
import com.eventledger.account.dto.TransactionRequest;
import com.eventledger.account.dto.TransactionResponse;

import java.math.BigDecimal;

public interface TransactionService {

    TransactionResponse applyTransaction(
            String accountId,
            TransactionRequest request);

    BigDecimal getBalance(String accountId);

    AccountDetailsResponse getAccountDetails(String accountId);
}
