package com.eventhub.security;

import com.eventhub.domain.UserAccount;
import io.jsonwebtoken.Claims;

/**
 * Signs and verifies EventHub access tokens. Kept as an interface so the
 * signing/verification concern can be mocked in web-slice tests and swapped
 * without touching AuthServiceImpl or JwtAuthenticationFilter.
 */
public interface JwtService {

    /** Issues a signed access token for the given account. */
    String generateToken(UserAccount account);

    /**
     * Verifies signature, structure, expiration, and signing algorithm, then
     * returns the claims. Throws io.jsonwebtoken.JwtException (or a subtype)
     * for any tampered, malformed, or expired token.
     */
    Claims parseAndValidate(String token);

    long getExpirationSeconds();
}
