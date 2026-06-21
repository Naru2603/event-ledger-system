package com.eventledger.gateway.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.Map;

public record EventRequest(
        @JsonProperty("eventId")
        String eventId,
        @JsonProperty("accountId")
        String accountId,
        @JsonProperty("type")
        String type,
        @JsonProperty("amount")
        BigDecimal amount,
        @JsonProperty("currency")
        String currency,
        @JsonProperty("eventTimestamp")
        String eventTimestamp,
        @JsonProperty("metadata")
        Map<String, Object> metadata
) {}
