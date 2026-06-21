package com.eventledger.gateway.dto;

import java.time.Instant;

public record ErrorResponse(
        int status,
        String message,
        String traceId,
        Instant timestamp
) {}
