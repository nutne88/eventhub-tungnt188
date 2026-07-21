package com.eventhub.dto.auth;

public record RegisterResponse(
        Long accountId,
        String email,
        String role,
        Long participantId
) {
}
