package com.eventhub.web;

import com.eventhub.controller.AuthController;
import com.eventhub.dto.auth.LoginResponse;
import com.eventhub.dto.auth.RegisterResponse;
import com.eventhub.exception.DuplicateEmailException;
import com.eventhub.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-slice test for AuthController: only the MVC layer is loaded, AuthService
 * is mocked, and Spring Security filters are switched off (addFilters = false)
 * so this file focuses purely on request/response mapping, validation, and
 * exception translation. The real credential-checking/JWT-issuing behavior is
 * covered end-to-end with a real Spring Security context in
 * SecurityIntegrationTest.
 */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @Test
    void register_validRequest_returns201WithLocation() throws Exception {
        RegisterResponse created = new RegisterResponse(1L, "thanh@example.com", "PARTICIPANT", 10L);
        when(authService.register(any())).thenReturn(created);

        String body = """
                {"fullName":"Nguyen Thanh","email":"thanh@example.com","password":"SecurePass123"}
                """;

        mockMvc.perform(post("/api/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/participants/10"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"));
    }

    @Test
    void register_shortPassword_returns400AndServiceNotCalled() throws Exception {
        String body = """
                {"fullName":"Nguyen Thanh","email":"thanh@example.com","password":"short"}
                """;

        mockMvc.perform(post("/api/auth/register").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[?(@.field=='password')]").exists());

        verifyNoInteractions(authService);
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        when(authService.register(any()))
                .thenThrow(new DuplicateEmailException("an account with email thanh@example.com already exists"));

        String body = """
                {"fullName":"Nguyen Thanh","email":"thanh@example.com","password":"SecurePass123"}
                """;

        mockMvc.perform(post("/api/auth/register").contentType("application/json").content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));

        verify(authService, never()).login(any());
    }

    @Test
    void login_validRequest_returns200WithToken() throws Exception {
        when(authService.login(any())).thenReturn(LoginResponse.bearer("signed.jwt.token", 3600L));

        String body = """
                {"email":"thanh@example.com","password":"SecurePass123"}
                """;

        mockMvc.perform(post("/api/auth/login").contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("signed.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void login_badCredentials_returns401NoToken() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("bad credentials"));

        String body = """
                {"email":"thanh@example.com","password":"WrongPassword"}
                """;

        mockMvc.perform(post("/api/auth/login").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void login_blankEmail_returns400AndServiceNotCalled() throws Exception {
        String body = """
                {"email":"","password":"SecurePass123"}
                """;

        mockMvc.perform(post("/api/auth/login").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        verifyNoInteractions(authService);
    }
}
