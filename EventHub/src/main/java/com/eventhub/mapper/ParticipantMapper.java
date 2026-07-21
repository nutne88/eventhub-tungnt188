package com.eventhub.mapper;

import com.eventhub.domain.Participant;
import com.eventhub.dto.participant.ParticipantResponse;
import org.springframework.stereotype.Component;

@Component
public class ParticipantMapper {

    public ParticipantResponse toResponse(Participant participant) {
        return new ParticipantResponse(
                participant.getId(),
                participant.getFullName(),
                participant.getEmail(),
                participant.getCreatedAt()
        );
    }
}
