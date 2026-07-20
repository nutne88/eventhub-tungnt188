package com.eventhub.repository;

import com.eventhub.domain.Event;
import com.eventhub.domain.Participant;
import com.eventhub.domain.Registration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {

    Page<Registration> findByEventId(Long eventId, Pageable pageable);

    Optional<Registration> findByEventIdAndParticipantId(Long eventId, Long participantId);

    Optional<Registration> findByIdAndEventId(Long registrationId, Long eventId);

    boolean existsByEventAndParticipantAndStatus(
            Event event, Participant participant, com.eventhub.domain.stat.RegistrationStatus status);
}