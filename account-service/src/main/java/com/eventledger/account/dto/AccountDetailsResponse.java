package com.eventledger.account.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AccountDetailsResponse(
        String accountId,
        BigDecimal balance,
        Instant createdAt,
        Instant lastUpdated,
        List<TransactionSummary> recentTransactions
) {
    public record TransactionSummary(
            String eventId,
            String type,
            BigDecimal amount,
            Instant eventTimestamp,
            Instant processedAt
    ) {
    }
}
