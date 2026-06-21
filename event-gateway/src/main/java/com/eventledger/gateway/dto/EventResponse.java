package com.eventledger.gateway.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record EventResponse(
        String eventId,
        String accountId,
        String type,
        BigDecimal amount,
        String currency,
        Instant eventTimestamp,
        Instant createdAt,
        String status,
        String traceId
) {}
