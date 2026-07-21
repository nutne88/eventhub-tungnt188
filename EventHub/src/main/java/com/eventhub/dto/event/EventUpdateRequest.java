package com.eventhub.dto.event;

import com.eventhub.domain.stat.EventStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Update-event input. availableSeats still cannot be set directly by the client;
 * the service recomputes/clamps it against capacity. Status transitions other than
 * cancellation go through this endpoint; cancellation has its own dedicated endpoint.
 */
public record EventUpdateRequest(

        @NotBlank(message = "title must not be blank")
        @Size(max = 150, message = "title must be at most 150 characters")
        String title,

        @NotBlank(message = "description must not be blank")
        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        @NotBlank(message = "location must not be blank")
        @Size(max = 200, message = "location must be at most 200 characters")
        String location,

        @NotNull(message = "startAt is required")
        java.time.Instant startAt,

        @NotNull(message = "capacity is required")
        @Positive(message = "capacity must be positive")
        Integer capacity,

        @NotNull(message = "status is required")
        EventStatus status
) {
}
