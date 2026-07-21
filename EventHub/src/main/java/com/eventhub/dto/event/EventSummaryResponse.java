package com.eventhub.dto.event;

import com.eventhub.domain.stat.EventStatus;

import java.time.Instant;

/** Lighter-weight representation used in paginated list responses. */
public record EventSummaryResponse(
        Long id,
        String title,
        String location,
        Instant startAt,
        Integer availableSeats,
        EventStatus status
) {
}
