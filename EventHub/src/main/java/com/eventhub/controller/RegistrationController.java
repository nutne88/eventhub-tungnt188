package com.eventhub.controller;

import com.eventhub.controller.support.PageRequestFactory;
import com.eventhub.dto.common.PageResponse;
import com.eventhub.dto.registration.RegistrationCreateRequest;
import com.eventhub.dto.registration.RegistrationResponse;
import com.eventhub.exception.MissingRequestDataException;
import com.eventhub.security.UserPrincipal;
import com.eventhub.service.RegistrationService;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/events/{eventId}/registrations")
public class RegistrationController {

    private static final String ADMIN = "EVENT_ADMIN";

    private final RegistrationService registrationService;
    private final PageRequestFactory pageRequestFactory;

    public RegistrationController(RegistrationService registrationService, PageRequestFactory pageRequestFactory) {
        this.registrationService = registrationService;
        this.pageRequestFactory = pageRequestFactory;
    }

    @PostMapping
    public ResponseEntity<RegistrationResponse> register(
            @PathVariable Long eventId,
            @RequestBody(required = false) RegistrationCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isAdmin = ADMIN.equals(principal.getRole());
        Long actingParticipantId = isAdmin ? null : principal.getParticipantId();

        Long targetParticipantId = (request != null && request.participantId() != null)
                ? request.participantId()
                : actingParticipantId;

        if (targetParticipantId == null) {
            throw new MissingRequestDataException("participantId is required when registering as EVENT_ADMIN");
        }

        RegistrationResponse created = registrationService.register(eventId, targetParticipantId, actingParticipantId);
        URI location = URI.create("/api/events/" + eventId + "/registrations/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public ResponseEntity<PageResponse<RegistrationResponse>> listForEvent(
            @PathVariable Long eventId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        var pageable = pageRequestFactory.build(page, size, "registeredAt", Sort.Direction.DESC);
        return ResponseEntity.ok(PageResponse.of(registrationService.listForEvent(eventId, pageable)));
    }

    @DeleteMapping("/{registrationId}")
    public ResponseEntity<Void> cancel(
            @PathVariable Long eventId,
            @PathVariable Long registrationId,
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isAdmin = ADMIN.equals(principal.getRole());
        Long actingParticipantId = isAdmin ? null : principal.getParticipantId();

        registrationService.cancel(eventId, registrationId, actingParticipantId);
        return ResponseEntity.noContent().build();
    }
}
