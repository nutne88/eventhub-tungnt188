package com.eventhub.mapper;

import com.eventhub.domain.Registration;
import com.eventhub.dto.registration.RegistrationResponse;
import org.springframework.stereotype.Component;

@Component
public class RegistrationMapper {

    public RegistrationResponse toResponse(Registration registration) {
        return new RegistrationResponse(
                registration.getId(),
                registration.getEvent().getId(),
                registration.getEvent().getTitle(),
                registration.getParticipant().getId(),
                registration.getParticipant().getEmail(),
                registration.getRegisteredAt(),
                registration.getCancelledAt(),
                registration.getStatus()
        );
    }
}
