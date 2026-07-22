package com.eventhub.security.impl;

import com.eventhub.config.JwtProperties;
import com.eventhub.domain.UserAccount;
import com.eventhub.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtServiceImpl implements JwtService {

    private final JwtProperties properties;
    private final Clock clock;
    private final SecretKey signingKey;

    public JwtServiceImpl(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        // HMAC-SHA signing key loaded from environment-based configuration
        // (eventhub.jwt.secret / JWT_SECRET); never hard-coded in source.
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String generateToken(UserAccount account) {
        Instant now = Instant.now(clock);
        Instant expiry = now.plus(Duration.ofMinutes(properties.getExpirationMinutes()));

        var builder = Jwts.builder()
                .subject(String.valueOf(account.getId()))
                .issuer(properties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim("email", account.getEmail())
                .claim("role", account.getRole().name());

        if (account.getParticipant() != null) {
            builder.claim("participantId", account.getParticipant().getId());
        }

        return builder.signWith(signingKey).compact();
    }

    @Override
    public Claims parseAndValidate(String token) {
        // Verifies signature + expiration + structure; explicitly pinned to the
        // HS256 verification key above rather than trusting an "alg" claim from the token.
        return Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(properties.getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    @Override
    public long getExpirationSeconds() {
        return Duration.ofMinutes(properties.getExpirationMinutes()).toSeconds();
    }
}
