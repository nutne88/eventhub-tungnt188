package com.eventhub.dto.participant;

import java.time.Instant;

public record ParticipantResponse(
        Long id,
        String fullName,
        String email,
        Instant createdAt
) {
}
