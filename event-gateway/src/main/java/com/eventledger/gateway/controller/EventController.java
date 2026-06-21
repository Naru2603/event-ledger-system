package com.eventledger.gateway.controller;

import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.dto.EventResponse;
import com.eventledger.gateway.service.EventService;
import com.eventledger.gateway.util.EventValidator;
import com.eventledger.gateway.util.TraceIdHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Optional;


@Slf4j
@RestController
@RequestMapping("/events")
public class EventController {
    private final EventService eventService;
    private final EventValidator eventValidator;

    public EventController(EventService eventService, EventValidator eventValidator) {
        this.eventService = eventService;
        this.eventValidator = eventValidator;
    }

    @PostMapping
    public ResponseEntity<?> createEvent(@RequestBody EventRequest request) {
        String traceId = TraceIdHolder.getTraceId();
        
        if (request == null) {
            log.warn("Null event request received with traceId: {}", traceId);
            throw new IllegalArgumentException("Event request cannot be null");
        }
        
        log.info("POST /events request received for event: {} with traceId: {}", request.eventId(), traceId);

        EventValidator.ValidationResult validation = eventValidator.validate(request);
        if (!validation.valid()) {
            log.warn("Validation failed for event {}: {}", request.eventId(), validation.errors());
            throw new IllegalArgumentException(String.join(", ", validation.errors()));
        }

        Optional<EventResponse> existing = eventService.findExisting(request.eventId());
        if (existing.isPresent()) {
            return ResponseEntity.ok(existing.get());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.processEvent(request));
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<?> getEvent(@PathVariable String eventId) {
        String traceId = TraceIdHolder.getTraceId();
        log.info("GET /events/{} request received with traceId: {}", eventId, traceId);
        return ResponseEntity.ok(eventService.getEvent(eventId));
    }

    @GetMapping
    public ResponseEntity<?> listEvents(@RequestParam(required = false) String account) {
        String traceId = TraceIdHolder.getTraceId();
        log.info("GET /events request received for account: {} with traceId: {}", account, traceId);

        if (account == null || account.isBlank()) {
            throw new IllegalArgumentException("account query parameter is required");
        }

        return ResponseEntity.ok(eventService.getEventsByAccount(account));
    }

}
