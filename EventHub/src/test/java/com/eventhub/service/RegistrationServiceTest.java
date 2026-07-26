package com.eventhub.service;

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
import com.eventhub.service.impl.RegistrationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pure Mockito unit tests: no Spring context is loaded. Uses a fixed Clock so
 * "event start time must be in the future" is deterministic across runs.
 */
@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private EventRepository eventRepository;
    @Mock
    private ParticipantRepository participantRepository;
    @Mock
    private RegistrationRepository registrationRepository;

    private final RegistrationMapper registrationMapper = new RegistrationMapper();
    private final Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

    private RegistrationServiceImpl service;

    private Event openEvent;
    private Participant participant;

    @BeforeEach
    void setUp() {
        service = new RegistrationServiceImpl(
                eventRepository, participantRepository, registrationRepository, registrationMapper, clock);

        openEvent = Event.create("Career Fair", "desc", "Hall A",
                FIXED_NOW.plus(Duration.ofDays(1)), 10, FIXED_NOW);
        openEvent.setId(1L);
        openEvent.setStatus(EventStatus.OPEN);
        openEvent.setAvailableSeats(10);

        participant = Participant.create("Nguyen Thanh", "thanh@example.com", FIXED_NOW);
        participant.setId(2L);
    }

    @Test
    void register_succeeds_createsRegistrationAndDecrementsSeats() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(openEvent));
        when(participantRepository.findById(2L)).thenReturn(Optional.of(participant));
        when(registrationRepository.findByEventIdAndParticipantId(1L, 2L)).thenReturn(Optional.empty());
        when(registrationRepository.save(any(Registration.class))).thenAnswer(inv -> inv.getArgument(0));

        RegistrationResponse response = service.register(1L, 2L, 2L);

        assertThat(response.status()).isEqualTo(RegistrationStatus.ACTIVE);
        assertThat(openEvent.getAvailableSeats()).isEqualTo(9);
        verify(registrationRepository).save(any(Registration.class));
    }

    @Test
    void register_eventFull_throwsAndLeavesSeatsAndRegistrationUnchanged() {
        openEvent.setAvailableSeats(0);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(openEvent));
        when(participantRepository.findById(2L)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> service.register(1L, 2L, 2L))
                .isInstanceOf(EventFullException.class);

        assertThat(openEvent.getAvailableSeats()).isZero();
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void register_eventNotOpen_throwsInvalidEventState() {
        openEvent.setStatus(EventStatus.DRAFT);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(openEvent));
        when(participantRepository.findById(2L)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> service.register(1L, 2L, 2L))
                .isInstanceOf(InvalidEventStateException.class);

        assertThat(openEvent.getAvailableSeats()).isEqualTo(10);
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void register_eventAlreadyStarted_throwsInvalidEventState() {
        openEvent.setStartAt(FIXED_NOW.minus(Duration.ofHours(1)));
        when(eventRepository.findById(1L)).thenReturn(Optional.of(openEvent));
        when(participantRepository.findById(2L)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> service.register(1L, 2L, 2L))
                .isInstanceOf(InvalidEventStateException.class);

        verify(registrationRepository, never()).save(any());
    }

    @Test
    void register_duplicateActiveRegistration_throwsAndDoesNotDecrementSeats() {
        Registration existingActive = Registration.open(openEvent, participant, FIXED_NOW.minus(Duration.ofDays(1)));
        when(eventRepository.findById(1L)).thenReturn(Optional.of(openEvent));
        when(participantRepository.findById(2L)).thenReturn(Optional.of(participant));
        when(registrationRepository.findByEventIdAndParticipantId(1L, 2L)).thenReturn(Optional.of(existingActive));

        assertThatThrownBy(() -> service.register(1L, 2L, 2L))
                .isInstanceOf(DuplicateRegistrationException.class);

        assertThat(openEvent.getAvailableSeats()).isEqualTo(10);
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void register_missingEvent_throwsResourceNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(1L, 2L, 2L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(registrationRepository, never()).save(any());
    }

    @Test
    void register_missingParticipant_throwsResourceNotFound() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(openEvent));
        when(participantRepository.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(1L, 2L, 2L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(registrationRepository, never()).save(any());
    }

    @Test
    void register_participantActingForSomeoneElse_throwsAccessDenied() {
        assertThatThrownBy(() -> service.register(1L, 2L, 999L))
                .isInstanceOf(AccessDeniedException.class);

        verify(eventRepository, never()).findById(any());
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void cancel_succeeds_restoresOneSeat() {
        openEvent.setAvailableSeats(5);
        Registration active = Registration.open(openEvent, participant, FIXED_NOW.minus(Duration.ofDays(1)));
        when(registrationRepository.findByIdAndEventId(10L, 1L)).thenReturn(Optional.of(active));

        service.cancel(1L, 10L, 2L);

        assertThat(active.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(active.getCancelledAt()).isEqualTo(FIXED_NOW);
        assertThat(openEvent.getAvailableSeats()).isEqualTo(6);
    }

    @Test
    void cancel_alreadyCancelled_throwsAndNeverRestoresMoreThanOneSeat() {
        openEvent.setAvailableSeats(5);
        Registration cancelled = Registration.open(openEvent, participant, FIXED_NOW.minus(Duration.ofDays(2)));
        cancelled.cancel(FIXED_NOW.minus(Duration.ofDays(1)));
        when(registrationRepository.findByIdAndEventId(10L, 1L)).thenReturn(Optional.of(cancelled));

        assertThatThrownBy(() -> service.cancel(1L, 10L, 2L))
                .isInstanceOf(InvalidCancellationException.class);

        assertThat(openEvent.getAvailableSeats()).isEqualTo(5);
    }

    @Test
    void cancel_missingRegistration_throwsResourceNotFound() {
        when(registrationRepository.findByIdAndEventId(10L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cancel(1L, 10L, 2L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void cancel_participantActingForSomeoneElse_throwsAccessDenied() {
        Registration active = Registration.open(openEvent, participant, FIXED_NOW.minus(Duration.ofDays(1)));
        when(registrationRepository.findByIdAndEventId(10L, 1L)).thenReturn(Optional.of(active));

        assertThatThrownBy(() -> service.cancel(1L, 10L, 999L))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(active.getStatus()).isEqualTo(RegistrationStatus.ACTIVE);
        assertThat(openEvent.getAvailableSeats()).isEqualTo(10);
    }
}
