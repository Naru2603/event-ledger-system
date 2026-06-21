package com.eventledger.gateway.util;

import com.eventledger.gateway.dto.EventRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("EventValidator Tests")
class EventValidatorTest {

    private EventValidator validator;

    @BeforeEach
    void setUp() {
        validator = new EventValidator();
    }

    @Test
    @DisplayName("Should validate a correct event request")
    void testValidEventRequest() {
        EventRequest request = new EventRequest(
                "evt-001",
                "acct-123",
                "CREDIT",
                new BigDecimal("100.00"),
                "USD",
                Instant.now().toString(),
                null
        );

        EventValidator.ValidationResult result = validator.validate(request);

        assertTrue(result.valid());
        assertEquals(0, result.errors().size());
    }

    @Test
    @DisplayName("Should fail validation for missing eventId")
    void testMissingEventId() {
        EventRequest request = new EventRequest(
                null,
                "acct-123",
                "CREDIT",
                new BigDecimal("100.00"),
                "USD",
                Instant.now().toString(),
                null
        );

        EventValidator.ValidationResult result = validator.validate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().contains("eventId is required"));
    }

    @Test
    @DisplayName("Should fail validation for negative amount")
    void testNegativeAmount() {
        EventRequest request = new EventRequest(
                "evt-001",
                "acct-123",
                "CREDIT",
                new BigDecimal("-50.00"),
                "USD",
                Instant.now().toString(),
                null
        );

        EventValidator.ValidationResult result = validator.validate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().stream()
                .anyMatch(e -> e.contains("amount must be greater than 0")));
    }

    @Test
    @DisplayName("Should fail validation for zero amount")
    void testZeroAmount() {
        EventRequest request = new EventRequest(
                "evt-001",
                "acct-123",
                "CREDIT",
                BigDecimal.ZERO,
                "USD",
                Instant.now().toString(),
                null
        );

        EventValidator.ValidationResult result = validator.validate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().stream()
                .anyMatch(e -> e.contains("amount must be greater than 0")));
    }

    @Test
    @DisplayName("Should fail validation for invalid transaction type")
    void testInvalidTransactionType() {
        EventRequest request = new EventRequest(
                "evt-001",
                "acct-123",
                "TRANSFER",
                new BigDecimal("100.00"),
                "USD",
                Instant.now().toString(),
                null
        );

        EventValidator.ValidationResult result = validator.validate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().stream()
                .anyMatch(e -> e.contains("CREDIT or DEBIT")));
    }

    @Test
    @DisplayName("Should fail validation for invalid ISO timestamp")
    void testInvalidTimestamp() {
        EventRequest request = new EventRequest(
                "evt-001",
                "acct-123",
                "CREDIT",
                new BigDecimal("100.00"),
                "USD",
                "not-a-timestamp",
                null
        );

        EventValidator.ValidationResult result = validator.validate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().stream()
                .anyMatch(e -> e.contains("ISO 8601")));
    }

    @Test
    @DisplayName("Should fail validation for multiple missing fields")
    void testMultipleMissingFields() {
        EventRequest request = new EventRequest(
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        EventValidator.ValidationResult result = validator.validate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().size() >= 5);
    }
}
