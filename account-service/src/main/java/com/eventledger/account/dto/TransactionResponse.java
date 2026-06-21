package com.eventledger.account.dto;

import java.math.BigDecimal;

public record TransactionResponse(
        String eventId,
        String accountId,
        BigDecimal balance,
        boolean success,
        String message
) {}
