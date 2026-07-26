package com.eventhub.security;

import com.eventhub.config.JwtProperties;
import com.eventhub.domain.UserAccount;
import com.eventhub.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full-context security tests covering the Task 5 minimum evidence list.
 * Each test rolls back via @Transactional so tests do not depend on order or
 * on each other's data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    private static final String FUTURE_START = Instant.now().plus(Duration.ofDays(30)).toString();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtProperties jwtProperties;

    private String registerParticipant(String fullName, String email, String password) throws Exception {
        String json = """
                {"fullName":"%s","email":"%s","password":"%s"}
                """.formatted(fullName, email, password);
        mockMvc.perform(post("/api/auth/register").contentType("application/json").content(json))
                .andExpect(status().isCreated());
        return email;
    }

    private String login(String email, String password) throws Exception {
        String json = """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
        String responseBody = mockMvc.perform(post("/api/auth/login").contentType("application/json").content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(responseBody);
        return node.get("accessToken").asText();
    }

    private void seedAdmin(String email, String rawPassword, boolean enabled) {
        UserAccount admin = UserAccount.createAdmin(email, passwordEncoder.encode(rawPassword), Instant.now());
        if (!enabled) {
            admin.setEnabled(false);
        }
        userAccountRepository.saveAndFlush(admin);
    }

    private String tamperedToken(String validToken) {
        // Flip the last character of the signature segment so the signature no longer verifies.
        char last = validToken.charAt(validToken.length() - 1);
        char replacement = (last == 'A') ? 'B' : 'A';
        return validToken.substring(0, validToken.length() - 1) + replacement;
    }

    private String expiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
        Instant past = Instant.now().minus(Duration.ofHours(2));
        return Jwts.builder()
                .subject("1")
                .issuer(jwtProperties.getIssuer())
                .issuedAt(Date.from(past))
                .expiration(Date.from(past.plus(Duration.ofMinutes(5))))
                .claim("role", "PARTICIPANT")
                .signWith(key)
                .compact();
    }

    // 1. participant registration stores an encoded password and cannot self-assign EVENT_ADMIN
    @Test
    void registration_storesEncodedPassword_andIsAlwaysParticipant() throws Exception {
        registerParticipant("Thanh", "thanh1@example.com", "SecurePass123");

        UserAccount stored = userAccountRepository.findByEmailIgnoreCase("thanh1@example.com").orElseThrow();
        assertThat(stored.getRole().name()).isEqualTo("PARTICIPANT");
        assertThat(stored.getPasswordHash()).isNotEqualTo("SecurePass123");
        assertThat(passwordEncoder.matches("SecurePass123", stored.getPasswordHash())).isTrue();
    }

    // 2. successful login returns a signed, non-expired token
    @Test
    void login_success_returnsSignedNonExpiredToken() throws Exception {
        registerParticipant("Thanh", "thanh2@example.com", "SecurePass123");
        String token = login("thanh2@example.com", "SecurePass123");

        assertThat(token).isNotBlank();
        SecretKey key = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
        var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        assertThat(claims.getExpiration()).isAfter(new Date());
    }

    // 3. wrong password returns 401 and no token
    @Test
    void login_wrongPassword_returns401NoToken() throws Exception {
        registerParticipant("Thanh", "thanh3@example.com", "SecurePass123");

        String json = """
                {"email":"thanh3@example.com","password":"WrongPassword"}
                """;
        mockMvc.perform(post("/api/auth/login").contentType("application/json").content(json))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    // 4. public endpoint without a token succeeds
    @Test
    void publicEndpoint_withoutToken_succeeds() throws Exception {
        mockMvc.perform(get("/api/events")).andExpect(status().isOk());
    }

    // 5. protected endpoint without a token returns 401
    @Test
    void protectedEndpoint_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/api/events").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }

    // 6. tampered or expired token returns 401
    @Test
    void tamperedToken_returns401() throws Exception {
        registerParticipant("Thanh", "thanh4@example.com", "SecurePass123");
        String token = login("thanh4@example.com", "SecurePass123");

        mockMvc.perform(get("/api/participants").header("Authorization", "Bearer " + tamperedToken(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredToken_returns401() throws Exception {
        mockMvc.perform(get("/api/participants").header("Authorization", "Bearer " + expiredToken()))
                .andExpect(status().isUnauthorized());
    }

    // 7. authenticated account with insufficient role returns 403
    @Test
    void participant_callingAdminOperation_returns403() throws Exception {
        registerParticipant("Thanh", "thanh5@example.com", "SecurePass123");
        String token = login("thanh5@example.com", "SecurePass123");

        String body = """
                {"title":"Fair","description":"d","location":"Hall","startAt":"%s","capacity":10}
                """.formatted(FUTURE_START);
        mockMvc.perform(post("/api/events").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    // 8. EVENT_ADMIN can perform an administrator operation
    @Test
    void admin_canCreateEvent() throws Exception {
        seedAdmin("admin1@example.com", "AdminPass123", true);
        String token = login("admin1@example.com", "AdminPass123");

        String body = """
                {"title":"Fair","description":"d","location":"Hall","startAt":"%s","capacity":10}
                """.formatted(FUTURE_START);
        mockMvc.perform(post("/api/events").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated());
    }

    // 9. PARTICIPANT can perform an allowed operation for their own identity.
    // Also exercised end-to-end as the required full HTTP-to-database workflow test:
    // register -> login -> admin opens an event -> participant registers (seat
    // decremented in the DB) -> participant cancels (seat restored in the DB).
    @Test
    void participant_canRegisterForThemselves_fullWorkflowUpdatesDatabase() throws Exception {
        seedAdmin("admin2@example.com", "AdminPass123", true);
        String adminToken = login("admin2@example.com", "AdminPass123");

        String createBody = """
                {"title":"Fair","description":"d","location":"Hall","startAt":"%s","capacity":10}
                """.formatted(FUTURE_START);
        String createResp = mockMvc.perform(post("/api/events").header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json").content(createBody))
                .andReturn().getResponse().getContentAsString();
        long eventId = objectMapper.readTree(createResp).get("id").asLong();

        String openBody = """
                {"title":"Fair","description":"d","location":"Hall","startAt":"%s","capacity":10,"status":"OPEN"}
                """.formatted(FUTURE_START);
        mockMvc.perform(put("/api/events/" + eventId).header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json").content(openBody))
                .andExpect(status().isOk());

        registerParticipant("Thanh", "thanh6@example.com", "SecurePass123");
        String participantToken = login("thanh6@example.com", "SecurePass123");

        String registerResp = mockMvc.perform(post("/api/events/" + eventId + "/registrations")
                        .header("Authorization", "Bearer " + participantToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long registrationId = objectMapper.readTree(registerResp).get("id").asLong();

        mockMvc.perform(get("/api/events/" + eventId))
                .andExpect(jsonPath("$.availableSeats").value(9));

        mockMvc.perform(delete("/api/events/" + eventId + "/registrations/" + registrationId)
                        .header("Authorization", "Bearer " + participantToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/events/" + eventId))
                .andExpect(jsonPath("$.availableSeats").value(10));
    }

    // 10. PARTICIPANT cannot register or cancel on behalf of another participant
    @Test
    void participant_cannotRegisterOnBehalfOfAnother() throws Exception {
        seedAdmin("admin3@example.com", "AdminPass123", true);
        String adminToken = login("admin3@example.com", "AdminPass123");

        String createBody = """
                {"title":"Fair","description":"d","location":"Hall","startAt":"%s","capacity":10}
                """.formatted(FUTURE_START);
        String createResp = mockMvc.perform(post("/api/events").header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json").content(createBody))
                .andReturn().getResponse().getContentAsString();
        long eventId = objectMapper.readTree(createResp).get("id").asLong();
        String openBody = """
                {"title":"Fair","description":"d","location":"Hall","startAt":"%s","capacity":10,"status":"OPEN"}
                """.formatted(FUTURE_START);
        mockMvc.perform(put("/api/events/" + eventId).header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json").content(openBody));

        registerParticipant("A", "participantA@example.com", "SecurePass123");
        String tokenA = login("participantA@example.com", "SecurePass123");

        registerParticipant("B", "participantB@example.com", "SecurePass123");
        String bAccount = userAccountRepository.findByEmailIgnoreCase("participantB@example.com").orElseThrow()
                .getParticipant().getId().toString();

        String maliciousBody = "{\"participantId\":" + bAccount + "}";
        mockMvc.perform(post("/api/events/" + eventId + "/registrations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType("application/json").content(maliciousBody))
                .andExpect(status().isForbidden());
    }

    // 11. disabled account behavior follows the documented contract: login is rejected with 401
    @Test
    void disabledAccount_loginReturns401() throws Exception {
        seedAdmin("disabled@example.com", "AdminPass123", false);

        String json = """
                {"email":"disabled@example.com","password":"AdminPass123"}
                """;
        mockMvc.perform(post("/api/auth/login").contentType("application/json").content(json))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }
}
