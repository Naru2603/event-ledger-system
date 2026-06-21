package com.eventledger.gateway.service;

import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.dto.EventResponse;

import java.util.List;
import java.util.Optional;

public interface EventService {

    EventResponse processEvent(EventRequest request);

    EventResponse getEvent(String eventId);

    Optional<EventResponse> findExisting(String eventId);

    List<EventResponse> getEventsByAccount(String accountId);
}