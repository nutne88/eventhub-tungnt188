package com.eventhub.mapper;

import com.eventhub.domain.Event;
import com.eventhub.dto.event.EventResponse;
import com.eventhub.dto.event.EventSummaryResponse;
import org.springframework.stereotype.Component;

@Component
public class EventMapper {

    public EventResponse toResponse(Event event) {
        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getLocation(),
                event.getStartAt(),
                event.getCapacity(),
                event.getAvailableSeats(),
                event.getStatus(),
                event.getCreatedAt()
        );
    }

    public EventSummaryResponse toSummary(Event event) {
        return new EventSummaryResponse(
                event.getId(),
                event.getTitle(),
                event.getLocation(),
                event.getStartAt(),
                event.getAvailableSeats(),
                event.getStatus()
        );
    }
}
