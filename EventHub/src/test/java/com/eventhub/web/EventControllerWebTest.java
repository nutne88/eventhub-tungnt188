package com.eventhub.web;

import com.eventhub.controller.EventController;
import com.eventhub.controller.support.PageRequestFactory;
import com.eventhub.domain.stat.EventStatus;
import com.eventhub.dto.event.EventResponse;
import com.eventhub.dto.event.EventSummaryResponse;
import com.eventhub.exception.InvalidEventStateException;
import com.eventhub.exception.ResourceNotFoundException;
import com.eventhub.service.EventService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-slice test: only the MVC layer is loaded, EventService is mocked, and
 * Spring Security filters are switched off (addFilters = false) so this file
 * can focus purely on request/response mapping, validation, and exception
 * translation. Authorization itself is covered separately in the security
 * integration test.
 */
@WebMvcTest(EventController.class)
@AutoConfigureMockMvc(addFilters = false)
class EventControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private EventService eventService;

    @MockBean
    private PageRequestFactory pageRequestFactory;

    @Test
    void create_validRequest_returns201WithLocation() throws Exception {
        Instant startAt = Instant.now().plusSeconds(30L * 24 * 3600).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        EventResponse created = new EventResponse(1L, "Career Fair", "desc", "Hall A",
                startAt, 100, 100, EventStatus.DRAFT, Instant.now());
        when(eventService.create(any())).thenReturn(created);

        String body = """
                {"title":"Career Fair","description":"desc","location":"Hall A","startAt":"%s","capacity":100}
                """.formatted(startAt);

        mockMvc.perform(post("/api/events").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/events/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Career Fair"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void create_blankTitle_returns400WithFieldErrorAndServiceNotCalled() throws Exception {
        String body = """
                {"title":"","description":"desc","location":"Hall A","startAt":"2027-01-01T10:00:00Z","capacity":100}
                """;

        mockMvc.perform(post("/api/events").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[?(@.field=='title')]").exists());

        verifyNoInteractions(eventService);
    }

    @Test
    void create_pastStartAt_returns400() throws Exception {
        String body = """
                {"title":"Fair","description":"desc","location":"Hall A","startAt":"2020-01-01T10:00:00Z","capacity":100}
                """;

        mockMvc.perform(post("/api/events").contentType("application/json").content(body))
                .andExpect(status().isBadRequest());

        verify(eventService, never()).create(any());
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        when(eventService.getById(99L)).thenThrow(new ResourceNotFoundException("event 99 was not found"));

        mockMvc.perform(get("/api/events/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/events/99"));
    }

    @Test
    void update_invalidStateTransition_returns409() throws Exception {
        when(eventService.update(eq(1L), any()))
                .thenThrow(new InvalidEventStateException("capacity cannot be reduced below active registrations"));

        String body = """
                {"title":"Fair","description":"desc","location":"Hall A","startAt":"2027-01-01T10:00:00Z","capacity":1,"status":"OPEN"}
                """;

        mockMvc.perform(put("/api/events/1").contentType("application/json").content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_EVENT_STATE"));
    }

    @Test
    void search_bindsQueryParamsAndReturnsPagedJson() throws Exception {
        when(pageRequestFactory.build(any(), any(), anyString(), any()))
                .thenReturn(PageRequest.of(0, 20));

        EventSummaryResponse summary = new EventSummaryResponse(
                1L, "Career Fair", "Hall A", Instant.parse("2027-01-01T10:00:00Z"), 100, EventStatus.OPEN);
        when(eventService.search(eq("career"), eq(EventStatus.OPEN), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/events")
                        .param("keyword", "career")
                        .param("status", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Career Fair"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
