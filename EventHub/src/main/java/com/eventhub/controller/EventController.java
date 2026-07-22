package com.eventhub.controller;

import com.eventhub.controller.support.PageRequestFactory;
import com.eventhub.domain.stat.EventStatus;
import com.eventhub.dto.common.PageResponse;
import com.eventhub.dto.event.EventCreateRequest;
import com.eventhub.dto.event.EventResponse;
import com.eventhub.dto.event.EventSummaryResponse;
import com.eventhub.dto.event.EventUpdateRequest;
import com.eventhub.service.EventService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;
    private final PageRequestFactory pageRequestFactory;

    public EventController(EventService eventService, PageRequestFactory pageRequestFactory) {
        this.eventService = eventService;
        this.pageRequestFactory = pageRequestFactory;
    }

    @PostMapping
    public ResponseEntity<EventResponse> create(@Valid @RequestBody EventCreateRequest request) {
        EventResponse created = eventService.create(request);
        return ResponseEntity.created(URI.create("/api/events/" + created.id())).body(created);
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<EventResponse> getById(@PathVariable Long eventId) {
        return ResponseEntity.ok(eventService.getById(eventId));
    }

    @GetMapping
    public ResponseEntity<PageResponse<EventSummaryResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) EventStatus status,
            @RequestParam(required = false) Instant startFrom,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        var pageable = pageRequestFactory.build(page, size, "startAt", Sort.Direction.ASC);
        var result = eventService.search(keyword, status, startFrom, pageable);
        return ResponseEntity.ok(PageResponse.of(result));
    }

    @PutMapping("/{eventId}")
    public ResponseEntity<EventResponse> update(@PathVariable Long eventId,
                                                 @Valid @RequestBody EventUpdateRequest request) {
        return ResponseEntity.ok(eventService.update(eventId, request));
    }

    @PostMapping("/{eventId}/cancellations")
    public ResponseEntity<EventResponse> cancel(@PathVariable Long eventId) {
        // Returns 200 + the updated event representation rather than 204: cancelling an
        // event is a state transition the caller typically wants to see reflected
        // immediately (new status), unlike registration cancellation which returns no body.
        return ResponseEntity.ok(eventService.cancel(eventId));
    }
}
