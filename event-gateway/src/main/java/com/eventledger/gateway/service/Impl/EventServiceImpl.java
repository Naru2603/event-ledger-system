package com.eventledger.gateway.service.Impl;

import com.eventledger.gateway.client.AccountServiceClient;
import com.eventledger.gateway.domain.Event;
import com.eventledger.gateway.domain.EventStatus;
import com.eventledger.gateway.domain.TransactionType;
import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.dto.EventResponse;
import com.eventledger.gateway.exception.AccountServiceUnavailableException;
import com.eventledger.gateway.exception.EventNotFoundException;
import com.eventledger.gateway.exception.EventProcessingException;
import com.eventledger.gateway.repository.EventRepository;
import com.eventledger.gateway.service.EventService;
import com.eventledger.gateway.util.TraceIdHolder;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final AccountServiceClient accountServiceClient;
    private final ObjectMapper objectMapper;
    private final Counter processedCounter;
    private final Counter failedCounter;

    public EventServiceImpl(
            EventRepository eventRepository,
            AccountServiceClient accountServiceClient,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry) {

        this.eventRepository = eventRepository;
        this.accountServiceClient = accountServiceClient;
        this.objectMapper = objectMapper;

        this.processedCounter = Counter.builder("event_ledger_events_total")
                .tag("result", "processed")
                .register(meterRegistry);

        this.failedCounter = Counter.builder("event_ledger_events_total")
                .tag("result", "failed")
                .register(meterRegistry);
    }

    @Override
    public EventResponse processEvent(EventRequest request) {

        String traceId = TraceIdHolder.getTraceId();

        if (request == null) {
            log.warn("Null event request received with traceId: {}", traceId);
            throw new IllegalArgumentException("Event request cannot be null");
        }

        log.info("Processing event: {} with traceId: {}", request.eventId(), traceId);

        Optional<Event> existingEvent = eventRepository.findByEventId(request.eventId());

        if (existingEvent.isPresent()) {
            log.info("Duplicate event detected: {}", request.eventId());
            return mapToResponse(existingEvent.get());
        }

        Event event = Event.builder()
                .eventId(request.eventId())
                .accountId(request.accountId())
                .type(TransactionType.from(request.type()))
                .amount(request.amount())
                .currency(request.currency())
                .eventTimestamp(Instant.parse(request.eventTimestamp()))
                .createdAt(Instant.now())
                .metadata(serializeMetadata(request))
                .traceId(traceId)
                .status(EventStatus.PENDING)
                .build();

        Event savedEvent;

        try {
            savedEvent = eventRepository.saveAndFlush(event);
            log.debug("Event saved to database: {}", savedEvent.getEventId());

        } catch (DataIntegrityViolationException race) {

            return eventRepository.findByEventId(request.eventId())
                    .map(this::mapToResponse)
                    .orElseThrow(() -> race);
        }

        try {

            var response = accountServiceClient.applyTransaction(savedEvent, traceId);

            if (response.success()) {
                savedEvent.setStatus(EventStatus.PROCESSED);
                processedCounter.increment();
                log.info("Event processed successfully: {}", savedEvent.getEventId());

            } else {
                savedEvent.setStatus(EventStatus.FAILED);
                failedCounter.increment();
                log.warn(
                        "Event processing failed: {} - {}",
                        savedEvent.getEventId(),
                        response.message());
            }

            eventRepository.save(savedEvent);
            return mapToResponse(savedEvent);

        } catch (AccountServiceUnavailableException e) {

            savedEvent.setStatus(EventStatus.FAILED);
            eventRepository.save(savedEvent);
            failedCounter.increment();

            throw e;
        }
    }

    private String serializeMetadata(EventRequest request) {

        if (request.metadata() == null) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(request.metadata());

        } catch (JsonProcessingException e) {
            throw new EventProcessingException(
                    "metadata must be valid JSON",
                    e);
        }
    }

    @Override
    public EventResponse getEvent(String eventId) {

        String traceId = TraceIdHolder.getTraceId();

        log.info(
                "Retrieving event: {} with traceId: {}",
                eventId,
                traceId);

        Event event = eventRepository.findByEventId(eventId)
                .orElseThrow(() -> {
                    log.warn("Event not found: {}", eventId);
                    return new EventNotFoundException(
                            "Event not found: " + eventId);
                });

        return mapToResponse(event);
    }

    @Override
    public Optional<EventResponse> findExisting(String eventId) {

        return eventRepository.findByEventId(eventId)
                .map(this::mapToResponse);
    }

    @Override
    public List<EventResponse> getEventsByAccount(String accountId) {

        String traceId = TraceIdHolder.getTraceId();

        log.info(
                "Retrieving events for account: {} with traceId: {}",
                accountId,
                traceId);

        try {

            List<Event> events =
                    eventRepository.findByAccountIdOrderByTimestamp(accountId);

            return events.stream()
                    .map(this::mapToResponse)
                    .toList();

        } catch (Exception e) {

            log.error(
                    "Error retrieving events for account {}: {}",
                    accountId,
                    e.getMessage());

            throw new EventProcessingException(
                    "Failed to retrieve events: " + e.getMessage(),
                    e);
        }
    }

    private EventResponse mapToResponse(Event event) {

        return new EventResponse(
                event.getEventId(),
                event.getAccountId(),
                event.getType().toString(),
                event.getAmount(),
                event.getCurrency(),
                event.getEventTimestamp(),
                event.getCreatedAt(),
                event.getStatus().toString(),
                event.getTraceId()
        );
    }
}
