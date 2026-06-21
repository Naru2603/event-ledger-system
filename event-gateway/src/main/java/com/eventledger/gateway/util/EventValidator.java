package com.eventledger.gateway.util;

import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.domain.TransactionType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class EventValidator {

    public record ValidationResult(boolean valid, List<String> errors) {}

    public ValidationResult validate(EventRequest request) {
        List<String> errors = new ArrayList<>();

        if (request == null) {
            errors.add("Event request cannot be null");
            return new ValidationResult(false, errors);
        }

        if (request.eventId() == null || request.eventId().isBlank()) {
            errors.add("eventId is required");
        }

        if (request.accountId() == null || request.accountId().isBlank()) {
            errors.add("accountId is required");
        }

        if (request.type() == null || request.type().isBlank()) {
            errors.add("type is required");
        } else if (TransactionType.from(request.type()) == null) {
            errors.add("type must be either CREDIT or DEBIT");
        }

        if (request.amount() == null) {
            errors.add("amount is required");
        } else if (request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            errors.add("amount must be greater than 0");
        }

        if (request.currency() == null || request.currency().isBlank()) {
            errors.add("currency is required");
        }

        if (request.eventTimestamp() == null || request.eventTimestamp().isBlank()) {
            errors.add("eventTimestamp is required");
        } else {
            try {
                Instant.parse(request.eventTimestamp());
            } catch (Exception e) {
                log.debug("Invalid timestamp format: {}", request.eventTimestamp(), e);
                errors.add("eventTimestamp must be a valid ISO 8601 timestamp");
            }
        }

        return new ValidationResult(errors.isEmpty(), errors);
    }
}
