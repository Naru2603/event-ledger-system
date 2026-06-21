package com.eventledger.gateway.service;

import com.eventledger.gateway.client.AccountServiceClient;
import com.eventledger.gateway.domain.Event;
import com.eventledger.gateway.domain.EventStatus;
import com.eventledger.gateway.domain.TransactionType;
import com.eventledger.gateway.dto.AccountServiceResponse;
import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.repository.EventRepository;
import com.eventledger.gateway.service.Impl.EventServiceImpl;
import com.eventledger.gateway.util.TraceIdHolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private AccountServiceClient accountServiceClient;

    private EventService eventService;

    @BeforeEach
    void setUp() {

        eventService = new EventServiceImpl(
                eventRepository,
                accountServiceClient,
                new ObjectMapper(),
                new SimpleMeterRegistry());

        TraceIdHolder.setTraceId("trace-unit");
    }

    @AfterEach
    void cleanTrace() {
        TraceIdHolder.clear();
    }

    @Test
    void duplicateDoesNotCallAccountService() {

        Event existing = stored("evt-1", "2026-05-15T10:00:00Z");

        when(eventRepository.findByEventId("evt-1"))
                .thenReturn(Optional.of(existing));

        var response = eventService.processEvent(
                request("evt-1", "2026-05-15T10:00:00Z"));

        assertEquals("evt-1", response.eventId());

        verifyNoInteractions(accountServiceClient);
    }

    @Test
    void marksSuccessfulEventProcessed() {

        Event saved = stored("evt-1", "2026-05-15T10:00:00Z");
        saved.setStatus(EventStatus.PENDING);

        when(eventRepository.findByEventId("evt-1"))
                .thenReturn(Optional.empty());

        when(eventRepository.saveAndFlush(any()))
                .thenReturn(saved);

        when(eventRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(accountServiceClient.applyTransaction(any(), anyString()))
                .thenReturn(
                        new AccountServiceResponse(
                                "acct-1",
                                BigDecimal.TEN,
                                true,
                                "applied"));

        var response = eventService.processEvent(
                request("evt-1", "2026-05-15T10:00:00Z"));

        assertEquals("PROCESSED", response.status());
    }

    @Test
    void mapsRepositoryOrderWithoutReorderingArrival() {

        Event early = stored("early", "2026-05-15T10:00:00Z");
        Event late = stored("late", "2026-05-15T15:00:00Z");

        when(eventRepository.findByAccountIdOrderByTimestamp("acct-1"))
                .thenReturn(List.of(early, late));

        var events = eventService.getEventsByAccount("acct-1");

        assertEquals(
                List.of("early", "late"),
                events.stream()
                        .map(event -> event.eventId())
                        .toList());
    }

    private EventRequest request(
            String eventId,
            String timestamp) {

        return new EventRequest(
                eventId,
                "acct-1",
                "CREDIT",
                BigDecimal.TEN,
                "USD",
                timestamp,
                null);
    }

    private Event stored(
            String eventId,
            String timestamp) {

        return Event.builder()
                .eventId(eventId)
                .accountId("acct-1")
                .type(TransactionType.CREDIT)
                .amount(BigDecimal.TEN)
                .currency("USD")
                .eventTimestamp(Instant.parse(timestamp))
                .createdAt(Instant.now())
                .status(EventStatus.PROCESSED)
                .traceId("trace-unit")
                .build();
    }
}
