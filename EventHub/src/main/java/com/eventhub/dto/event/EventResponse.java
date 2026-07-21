package com.eventhub.dto.event;

import com.eventhub.domain.stat.EventStatus;

import java.time.Instant;

/** Detail representation returned for a single event. */
public record EventResponse(
        Long id,
        String title,
        String description,
        String location,
        Instant startAt,
        Integer capacity,
        Integer availableSeats,
        EventStatus status,
        Instant createdAt
) {
}
