package com.eventhub.dto.registration;

/**
 * participantId is optional: a PARTICIPANT registering for themselves may omit it
 * (their own identity is taken from the authenticated JWT). An EVENT_ADMIN acting
 * on behalf of someone else must supply it explicitly.
 */
public record RegistrationCreateRequest(Long participantId) {
}
