package com.eventhub.dto.event;

import jakarta.validation.constraints.*;

/**
 * Create-event input. availableSeats and status are intentionally absent:
 * a client must never set the seat counter directly, and a new event always
 * starts as DRAFT (server-owned).
 */
public record EventCreateRequest(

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
        @Future(message = "startAt must be in the future")
        java.time.Instant startAt,

        @NotNull(message = "capacity is required")
        @Positive(message = "capacity must be positive")
        Integer capacity
) {
    // status is not part of create input: a new event always starts as DRAFT (server-owned).
}
