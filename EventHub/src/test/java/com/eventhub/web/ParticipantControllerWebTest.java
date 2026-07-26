package com.eventhub.web;

import com.eventhub.controller.ParticipantController;
import com.eventhub.controller.support.PageRequestFactory;
import com.eventhub.dto.participant.ParticipantResponse;
import com.eventhub.exception.DuplicateEmailException;
import com.eventhub.exception.ResourceNotFoundException;
import com.eventhub.service.ParticipantService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-slice test for ParticipantController: only the MVC layer is loaded,
 * ParticipantService is mocked, and Spring Security filters are switched off
 * (addFilters = false) so this file focuses purely on request/response
 * mapping, validation, and exception translation. Authorization itself
 * (EVENT_ADMIN-only access) is covered separately in SecurityIntegrationTest.
 */
@WebMvcTest(ParticipantController.class)
@AutoConfigureMockMvc(addFilters = false)
class ParticipantControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ParticipantService participantService;

    @MockBean
    private PageRequestFactory pageRequestFactory;

    @Test
    void create_validRequest_returns201WithLocation() throws Exception {
        ParticipantResponse created = new ParticipantResponse(1L, "Nguyen Thanh", "thanh@example.com", Instant.now());
        when(participantService.create(any())).thenReturn(created);

        String body = """
                {"fullName":"Nguyen Thanh","email":"thanh@example.com"}
                """;

        mockMvc.perform(post("/api/participants").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/participants/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("thanh@example.com"));
    }

    @Test
    void create_blankFullName_returns400WithFieldErrorAndServiceNotCalled() throws Exception {
        String body = """
                {"fullName":"","email":"thanh@example.com"}
                """;

        mockMvc.perform(post("/api/participants").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[?(@.field=='fullName')]").exists());

        verifyNoInteractions(participantService);
    }

    @Test
    void create_malformedEmail_returns400() throws Exception {
        String body = """
                {"fullName":"Nguyen Thanh","email":"not-an-email"}
                """;

        mockMvc.perform(post("/api/participants").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        verify(participantService, never()).create(any());
    }

    @Test
    void create_duplicateEmail_returns409() throws Exception {
        when(participantService.create(any()))
                .thenThrow(new DuplicateEmailException("a participant with email thanh@example.com already exists"));

        String body = """
                {"fullName":"Nguyen Thanh","email":"thanh@example.com"}
                """;

        mockMvc.perform(post("/api/participants").contentType("application/json").content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        when(participantService.getById(99L))
                .thenThrow(new ResourceNotFoundException("participant 99 was not found"));

        mockMvc.perform(get("/api/participants/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/participants/99"));
    }

    @Test
    void list_returnsPagedJson() throws Exception {
        when(pageRequestFactory.build(any(), any(), anyString(), any()))
                .thenReturn(PageRequest.of(0, 20));

        ParticipantResponse p = new ParticipantResponse(1L, "Nguyen Thanh", "thanh@example.com", Instant.now());
        when(participantService.list(any()))
                .thenReturn(new PageImpl<>(List.of(p), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/participants"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
