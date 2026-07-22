package com.eventhub.service;

import com.eventhub.domain.stat.EventStatus;
import com.eventhub.dto.event.EventCreateRequest;
import com.eventhub.dto.event.EventResponse;
import com.eventhub.dto.event.EventSummaryResponse;
import com.eventhub.dto.event.EventUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;

/**
 * Event use cases. The controller depends only on this interface, never on
 * EventServiceImpl, so the HTTP layer and the transactional business logic
 * stay decoupled and independently testable.
 */
public interface EventService {

    EventResponse create(EventCreateRequest request);

    EventResponse getById(Long eventId);

    Page<EventSummaryResponse> search(String keyword, EventStatus status, Instant startFrom, Pageable pageable);

    EventResponse update(Long eventId, EventUpdateRequest request);

    EventResponse cancel(Long eventId);
}
