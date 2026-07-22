package com.eventhub.service;

import com.eventhub.dto.participant.ParticipantCreateRequest;
import com.eventhub.dto.participant.ParticipantResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ParticipantService {

    ParticipantResponse create(ParticipantCreateRequest request);

    ParticipantResponse getById(Long participantId);

    Page<ParticipantResponse> list(Pageable pageable);
}
