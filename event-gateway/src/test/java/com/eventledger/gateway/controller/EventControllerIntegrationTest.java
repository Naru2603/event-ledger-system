package com.eventledger.gateway.controller;

import com.eventledger.gateway.dto.EventRequest;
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
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("EventController Integration Tests")
class EventControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Should handle health check")
    void testHealthCheck() throws Exception {
        mockMvc.perform(get("/events/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Should validate required fields in event request")
    void testEventValidationMissingFields() throws Exception {
        EventRequest invalidRequest = new EventRequest(
                null, // missing eventId
                "acct-123",
                "CREDIT",
                new BigDecimal("100.00"),
                "USD",
                Instant.now().toString(),
                null
        );

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("eventId is required")));
    }

    @Test
    @DisplayName("Should reject negative amounts")
    void testEventValidationNegativeAmount() throws Exception {
        EventRequest invalidRequest = new EventRequest(
                "evt-001",
                "acct-123",
                "CREDIT",
                new BigDecimal("-100.00"), // negative amount
                "USD",
                Instant.now().toString(),
                null
        );

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("amount must be greater than 0")));
    }

    @Test
    @DisplayName("Should reject invalid transaction type")
    void testEventValidationInvalidType() throws Exception {
        EventRequest invalidRequest = new EventRequest(
                "evt-001",
                "acct-123",
                "INVALID", // invalid type
                new BigDecimal("100.00"),
                "USD",
                Instant.now().toString(),
                null
        );

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("CREDIT or DEBIT")));
    }

    @Test
    @DisplayName("Should list events with account query parameter")
    void testListEventsRequiresAccountParameter() throws Exception {
        mockMvc.perform(get("/events"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("account query parameter is required")));
    }
}
