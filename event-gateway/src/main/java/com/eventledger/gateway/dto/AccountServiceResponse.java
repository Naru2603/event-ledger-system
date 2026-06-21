package com.eventledger.gateway.dto;

import java.math.BigDecimal;

public record AccountServiceResponse(
        String accountId,
        BigDecimal balance,
        boolean success,
        String message
) {}
