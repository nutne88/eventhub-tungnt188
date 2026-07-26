package com.eventhub.repository;

import com.eventhub.domain.Event;
import com.eventhub.domain.Participant;
import com.eventhub.domain.Registration;
import com.eventhub.domain.stat.EventStatus;
import com.eventhub.domain.stat.RegistrationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the documented registration integrity strategy: the database carries
 * a unique constraint on (event_id, participant_id), so at most one row - active
 * or cancelled - can ever exist for a given pair. Re-registration after
 * cancellation must reuse that row (see RegistrationServiceImpl.reactivate),
 * never insert a second one.
 */
@DataJpaTest
class RegistrationRepositoryTest {

    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private ParticipantRepository participantRepository;
    @Autowired
    private RegistrationRepository registrationRepository;

    private Event persistEvent() {
        Instant now = Instant.now();
        Event event = Event.create("Career Fair", "d", "Hall", now.plusSeconds(3600), 10, now);
        event.setStatus(EventStatus.OPEN);
        return eventRepository.saveAndFlush(event);
    }

    private Participant persistParticipant(String email) {
        return participantRepository.saveAndFlush(Participant.create("Name", email, Instant.now()));
    }

    @Test
    void secondRegistrationForSamePair_violatesUniqueConstraint_onFlush() {
        Event event = persistEvent();
        Participant participant = persistParticipant("a@example.com");

        registrationRepository.saveAndFlush(Registration.open(event, participant, Instant.now()));

        Registration second = Registration.open(event, participant, Instant.now());

        assertThatThrownBy(() -> registrationRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByEventId_returnsPagedRegistrations() {
        Event event = persistEvent();
        Participant p1 = persistParticipant("p1@example.com");
        Participant p2 = persistParticipant("p2@example.com");
        registrationRepository.saveAndFlush(Registration.open(event, p1, Instant.now()));
        registrationRepository.saveAndFlush(Registration.open(event, p2, Instant.now()));

        Page<Registration> page = registrationRepository.findByEventId(event.getId(), PageRequest.of(0, 1));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).hasSize(1);
    }

    @Test
    void existsByEventAndParticipantAndStatus_reflectsActiveOnly() {
        Event event = persistEvent();
        Participant participant = persistParticipant("c@example.com");
        Registration registration = registrationRepository.saveAndFlush(
                Registration.open(event, participant, Instant.now()));

        assertThat(registrationRepository.existsByEventAndParticipantAndStatus(
                event, participant, RegistrationStatus.ACTIVE)).isTrue();

        registration.cancel(Instant.now());
        registrationRepository.saveAndFlush(registration);

        assertThat(registrationRepository.existsByEventAndParticipantAndStatus(
                event, participant, RegistrationStatus.ACTIVE)).isFalse();
    }
}
