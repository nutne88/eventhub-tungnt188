package com.eventhub.service.impl;

import com.eventhub.domain.Event;
import com.eventhub.domain.stat.EventStatus;
import com.eventhub.dto.event.EventCreateRequest;
import com.eventhub.dto.event.EventResponse;
import com.eventhub.dto.event.EventSummaryResponse;
import com.eventhub.dto.event.EventUpdateRequest;
import com.eventhub.exception.InvalidEventStateException;
import com.eventhub.exception.ResourceNotFoundException;
import com.eventhub.mapper.EventMapper;
import com.eventhub.repository.EventRepository;
import com.eventhub.service.EventService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final EventMapper eventMapper;
    private final Clock clock;

    public EventServiceImpl(EventRepository eventRepository, EventMapper eventMapper, Clock clock) {
        this.eventRepository = eventRepository;
        this.eventMapper = eventMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public EventResponse create(EventCreateRequest request) {
        Event event = Event.create(
                request.title(),
                request.description(),
                request.location(),
                request.startAt(),
                request.capacity(),
                Instant.now(clock));
        Event saved = eventRepository.save(event);
        return eventMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EventResponse getById(Long eventId) {
        return eventMapper.toResponse(findEventOrThrow(eventId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventSummaryResponse> search(String keyword, EventStatus status, Instant startFrom, Pageable pageable) {
        Page<Event> page = eventRepository.search(blankToNull(keyword), status, startFrom, pageable);
        return page.map(eventMapper::toSummary);
    }

    @Override
    @Transactional
    public EventResponse update(Long eventId, EventUpdateRequest request) {
        Event event = findEventOrThrow(eventId);

        // availableSeats is never taken from client input. Re-derive it from the
        // current number of seats already taken so a capacity change cannot silently
        // create or destroy seats out of thin air.
        int seatsTaken = event.getCapacity() - event.getAvailableSeats();
        int newAvailableSeats = request.capacity() - seatsTaken;
        if (newAvailableSeats < 0) {
            throw new InvalidEventStateException(
                    "capacity cannot be reduced below the number of active registrations (" + seatsTaken + ")");
        }

        event.applyUpdate(request.title(), request.description(), request.location(),
                request.startAt(), request.capacity(), request.status());
        event.setAvailableSeats(newAvailableSeats);

        return eventMapper.toResponse(event);
    }

    @Override
    @Transactional
    public EventResponse cancel(Long eventId) {
        Event event = findEventOrThrow(eventId);
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new InvalidEventStateException("event is already cancelled");
        }
        // Cancelling only blocks new registrations (enforced in RegistrationServiceImpl by
        // requiring status == OPEN). Existing ACTIVE registrations are intentionally left
        // untouched here; bulk-cancelling them is documented as optional scope in the README.
        event.cancel();
        return eventMapper.toResponse(event);
    }

    private Event findEventOrThrow(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("event " + eventId + " was not found"));
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
