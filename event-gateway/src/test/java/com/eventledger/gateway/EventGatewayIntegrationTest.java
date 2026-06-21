package com.eventledger.gateway;

import com.eventledger.gateway.client.AccountServiceClient;
import com.eventledger.gateway.dto.AccountServiceResponse;
import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.repository.EventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EventGatewayIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventRepository eventRepository;

    @MockBean
    private AccountServiceClient accountServiceClient;

    @BeforeEach
    void setUp() {
        eventRepository.deleteAll();
    }

    @Test
    void testProcessEventSuccessfully() throws Exception {

        when(accountServiceClient.applyTransaction(any(), anyString()))
                .thenReturn(
                        new AccountServiceResponse(
                                "acct-integration-001",
                                new BigDecimal("250.50"),
                                true,
                                "Transaction applied successfully"
                        ));

        EventRequest request = new EventRequest(
                "evt-integration-001",
                "acct-integration-001",
                "CREDIT",
                new BigDecimal("250.50"),
                "USD",
                Instant.now().toString(),
                null
        );

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    void testDuplicateEventHandling() throws Exception {

        when(accountServiceClient.applyTransaction(any(), anyString()))
                .thenReturn(
                        new AccountServiceResponse(
                                "acct-dup-001",
                                new BigDecimal("100.00"),
                                true,
                                "Transaction applied successfully"
                        ));

        EventRequest request = new EventRequest(
                "evt-dup-integration-001",
                "acct-dup-001",
                "DEBIT",
                new BigDecimal("100.00"),
                "USD",
                Instant.now().toString(),
                null
        );

        String body = objectMapper.writeValueAsString(request);

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }
}
