package com.eventhub.repository;

import com.eventhub.domain.Participant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class ParticipantRepositoryTest {

    @Autowired
    private ParticipantRepository participantRepository;

    @Test
    void duplicateEmail_violatesUniqueConstraint_onFlush() {
        Instant now = Instant.now();
        participantRepository.saveAndFlush(Participant.create("Thanh", "thanh@example.com", now));

        Participant duplicate = Participant.create("Someone Else", "thanh@example.com", now);

        assertThatThrownBy(() -> participantRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByEmailIgnoreCase_matchesRegardlessOfCase() {
        Instant now = Instant.now();
        participantRepository.saveAndFlush(Participant.create("Thanh", "Thanh@Example.com", now));

        assertThat(participantRepository.findByEmailIgnoreCase("thanh@example.com")).isPresent();
        assertThat(participantRepository.existsByEmailIgnoreCase("THANH@EXAMPLE.COM")).isTrue();
    }
}
