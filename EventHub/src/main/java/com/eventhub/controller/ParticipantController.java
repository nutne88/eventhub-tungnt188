package com.eventhub.controller;

import com.eventhub.controller.support.PageRequestFactory;
import com.eventhub.dto.common.PageResponse;
import com.eventhub.dto.participant.ParticipantCreateRequest;
import com.eventhub.dto.participant.ParticipantResponse;
import com.eventhub.service.ParticipantService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/participants")
public class ParticipantController {

    private final ParticipantService participantService;
    private final PageRequestFactory pageRequestFactory;

    public ParticipantController(ParticipantService participantService, PageRequestFactory pageRequestFactory) {
        this.participantService = participantService;
        this.pageRequestFactory = pageRequestFactory;
    }

    @PostMapping
    public ResponseEntity<ParticipantResponse> create(@Valid @RequestBody ParticipantCreateRequest request) {
        ParticipantResponse created = participantService.create(request);
        return ResponseEntity.created(URI.create("/api/participants/" + created.id())).body(created);
    }

    @GetMapping("/{participantId}")
    public ResponseEntity<ParticipantResponse> getById(@PathVariable Long participantId) {
        return ResponseEntity.ok(participantService.getById(participantId));
    }

    @GetMapping
    public ResponseEntity<PageResponse<ParticipantResponse>> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        var pageable = pageRequestFactory.build(page, size, "fullName", Sort.Direction.ASC);
        return ResponseEntity.ok(PageResponse.of(participantService.list(pageable)));
    }
}
