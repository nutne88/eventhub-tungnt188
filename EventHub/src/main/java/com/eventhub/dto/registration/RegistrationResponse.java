package com.eventhub.dto.registration;

import com.eventhub.domain.stat.RegistrationStatus;

import java.time.Instant;

public record RegistrationResponse(
        Long id,
        Long eventId,
        String eventTitle,
        Long participantId,
        String participantEmail,
        Instant registeredAt,
        Instant cancelledAt,
        RegistrationStatus status
) {
}
