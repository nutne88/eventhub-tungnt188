package com.eventhub.service.impl;

import com.eventhub.domain.Participant;
import com.eventhub.dto.participant.ParticipantCreateRequest;
import com.eventhub.dto.participant.ParticipantResponse;
import com.eventhub.exception.DuplicateEmailException;
import com.eventhub.exception.ResourceNotFoundException;
import com.eventhub.mapper.ParticipantMapper;
import com.eventhub.repository.ParticipantRepository;
import com.eventhub.service.ParticipantService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class ParticipantServiceImpl implements ParticipantService {

    private final ParticipantRepository participantRepository;
    private final ParticipantMapper participantMapper;
    private final Clock clock;

    public ParticipantServiceImpl(ParticipantRepository participantRepository,
                                   ParticipantMapper participantMapper,
                                   Clock clock) {
        this.participantRepository = participantRepository;
        this.participantMapper = participantMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ParticipantResponse create(ParticipantCreateRequest request) {
        if (participantRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateEmailException("a participant with email " + request.email() + " already exists");
        }
        Participant participant = Participant.create(request.fullName(), request.email(), Instant.now(clock));
        try {
            Participant saved = participantRepository.save(participant);
            return participantMapper.toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            // Guards the race between the existence check above and the insert itself;
            // the unique constraint on participants.email is the durable source of truth.
            throw new DuplicateEmailException("a participant with email " + request.email() + " already exists");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ParticipantResponse getById(Long participantId) {
        Participant participant = participantRepository.findById(participantId)
                .orElseThrow(() -> new ResourceNotFoundException("participant " + participantId + " was not found"));
        return participantMapper.toResponse(participant);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ParticipantResponse> list(Pageable pageable) {
        return participantRepository.findAll(pageable).map(participantMapper::toResponse);
    }
}
