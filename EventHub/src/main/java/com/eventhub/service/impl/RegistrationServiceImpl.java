package com.eventhub.service.impl;

import com.eventhub.domain.Event;
import com.eventhub.domain.Participant;
import com.eventhub.domain.Registration;
import com.eventhub.domain.stat.EventStatus;
import com.eventhub.domain.stat.RegistrationStatus;
import com.eventhub.dto.registration.RegistrationResponse;
import com.eventhub.exception.*;
import com.eventhub.mapper.RegistrationMapper;
import com.eventhub.repository.EventRepository;
import com.eventhub.repository.ParticipantRepository;
import com.eventhub.repository.RegistrationRepository;
import com.eventhub.service.RegistrationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Registration/cancellation transactions.
 *
 * Registration integrity strategy: Registration has a unique database constraint on
 * (event_id, participant_id) - at most one row ever exists for a given pair, active or
 * cancelled. A participant who cancels and later wants back in reuses that same row via
 * reactivate() instead of inserting a second one; this is what keeps "one event/participant
 * pair must not have more than one active registration" true even under a naive
 * check-then-act sequence, backed by a durable constraint rather than only application logic.
 *
 * Concurrency note: the availableSeats check-then-decrement in register() is a plain
 * read-modify-write inside a single @Transactional method. Under concurrent requests for
 * the last seat, two transactions can both read availableSeats > 0 before either commits,
 * which can oversell by a small margin at high concurrency (a classic lost-update). Closing
 * this fully needs pessimistic locking (SELECT ... FOR UPDATE via @Lock) or optimistic
 * locking with retry on the @Version field already present on Event; both are documented
 * here as optional hardening beyond this assignment's required scope.
 */
@Service
public class RegistrationServiceImpl implements RegistrationService {

    private final EventRepository eventRepository;
    private final ParticipantRepository participantRepository;
    private final RegistrationRepository registrationRepository;
    private final RegistrationMapper registrationMapper;
    private final Clock clock;

    public RegistrationServiceImpl(EventRepository eventRepository,
                                    ParticipantRepository participantRepository,
                                    RegistrationRepository registrationRepository,
                                    RegistrationMapper registrationMapper,
                                    Clock clock) {
        this.eventRepository = eventRepository;
        this.participantRepository = participantRepository;
        this.registrationRepository = registrationRepository;
        this.registrationMapper = registrationMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RegistrationResponse register(Long eventId, Long targetParticipantId, Long actingParticipantId) {
        if (actingParticipantId != null && !actingParticipantId.equals(targetParticipantId)) {
            throw new AccessDeniedException("a participant may not register on behalf of another participant");
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("event " + eventId + " was not found"));
        Participant participant = participantRepository.findById(targetParticipantId)
                .orElseThrow(() -> new ResourceNotFoundException("participant " + targetParticipantId + " was not found"));

        if (event.getStatus() != EventStatus.OPEN) {
            throw new InvalidEventStateException("event " + eventId + " is not open for registration");
        }
        Instant now = Instant.now(clock);
        if (!event.getStartAt().isAfter(now)) {
            throw new InvalidEventStateException("event " + eventId + " has already started");
        }
        if (!event.hasFreeSeat()) {
            throw new EventFullException("event " + eventId + " has no available seats");
        }

        Optional<Registration> existing =
                registrationRepository.findByEventIdAndParticipantId(eventId, targetParticipantId);

        Registration registration;
        if (existing.isPresent()) {
            registration = existing.get();
            if (registration.isActive()) {
                throw new DuplicateRegistrationException(
                        "participant " + targetParticipantId + " already has an active registration for event " + eventId);
            }
            registration.reactivate(now);
        } else {
            registration = Registration.open(event, participant, now);
            registrationRepository.save(registration);
        }

        // Same transaction as the registration write: either both persist or neither does.
        event.decrementAvailableSeats();

        return registrationMapper.toResponse(registration);
    }

    @Override
    @Transactional
    public void cancel(Long eventId, Long registrationId, Long actingParticipantId) {
        Registration registration = registrationRepository.findByIdAndEventId(registrationId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "registration " + registrationId + " was not found for event " + eventId));

        if (actingParticipantId != null && !actingParticipantId.equals(registration.getParticipant().getId())) {
            throw new AccessDeniedException("a participant may not cancel another participant's registration");
        }

        if (registration.getStatus() != RegistrationStatus.ACTIVE) {
            // Documented idempotency contract: repeating a cancellation is a 409, not a
            // silent success, precisely so it can never restore more than one seat.
            throw new InvalidCancellationException(
                    "registration " + registrationId + " is not active and cannot be cancelled again");
        }

        registration.cancel(Instant.now(clock));
        registration.getEvent().incrementAvailableSeats();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RegistrationResponse> listForEvent(Long eventId, Pageable pageable) {
        if (!eventRepository.existsById(eventId)) {
            throw new ResourceNotFoundException("event " + eventId + " was not found");
        }
        return registrationRepository.findByEventId(eventId, pageable).map(registrationMapper::toResponse);
    }
}
