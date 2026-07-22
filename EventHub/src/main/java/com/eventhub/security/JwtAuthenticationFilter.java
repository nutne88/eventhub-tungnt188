package com.eventhub.security;

import com.eventhub.domain.UserAccount;
import com.eventhub.repository.UserAccountRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Stateless bearer-token authentication. Reads Authorization: Bearer <token>,
 * validates signature/expiration/structure via JwtService, then re-loads the
 * account from the database so a token cannot outlive an account being
 * disabled after issuance. Never sets an authenticated context on failure -
 * that is left to RestAuthenticationEntryPoint to turn into a 401.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserAccountRepository userAccountRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserAccountRepository userAccountRepository) {
        this.jwtService = jwtService;
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                     FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length());
            try {
                Claims claims = jwtService.parseAndValidate(token);
                Long accountId = Long.valueOf(claims.getSubject());

                Optional<UserAccount> account = userAccountRepository.findById(accountId);
                if (account.isPresent() && account.get().isEnabled()) {
                    UserPrincipal principal = new UserPrincipal(account.get());
                    var authentication = new UsernamePasswordAuthenticationToken(
                            principal, null, principal.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
                // Missing or disabled account: leave context unauthenticated -> entry point -> 401.
            } catch (JwtException | NumberFormatException ex) {
                // Tampered, malformed, or expired token: leave context unauthenticated -> 401.
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }
}
