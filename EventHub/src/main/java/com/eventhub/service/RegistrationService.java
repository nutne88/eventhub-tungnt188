package com.eventhub.service;

import com.eventhub.dto.registration.RegistrationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Registration/cancellation use cases.
 *
 * Ownership is enforced here, not in the controller: {@code actingParticipantId} is the
 * participant identity resolved from the authenticated principal's JWT (null when the
 * caller holds EVENT_ADMIN, which may act for any participant). When non-null, it must
 * match the participant being registered/cancelled or the call is rejected with
 * AccessDeniedException - this keeps "must not act on behalf of another participant" a
 * single, testable rule instead of duplicated HTTP-layer logic. No ResponseEntity or
 * HTTP status decision is made here, only the domain-level authorization exception.
 */
public interface RegistrationService {

    RegistrationResponse register(Long eventId, Long targetParticipantId, Long actingParticipantId);

    void cancel(Long eventId, Long registrationId, Long actingParticipantId);

    Page<RegistrationResponse> listForEvent(Long eventId, Pageable pageable);
}
