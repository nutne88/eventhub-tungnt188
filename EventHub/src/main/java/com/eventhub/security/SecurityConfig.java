package com.eventhub.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Component-based SecurityFilterChain implementing the required authorization matrix.
 *
 * CSRF: disabled. This is a stateless bearer-token API with no browser session/cookie
 * to protect against CSRF - every mutating request must already carry an
 * Authorization: Bearer token that a third-party site cannot obtain.
 *
 * CORS: not configured. No browser client origin is part of this assignment's required
 * scope, so no CORS mapping is registered rather than risking an overly permissive default.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = "EVENT_ADMIN";
    private static final String PARTICIPANT = "PARTICIPANT";

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                           CustomUserDetailsService userDetailsService,
                           PasswordEncoder passwordEncoder,
                           RestAuthenticationEntryPoint authenticationEntryPoint,
                           RestAccessDeniedHandler accessDeniedHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(authenticationProvider())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        // Public: account registration/login
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()

                        // Public: event read access
                        .requestMatchers(HttpMethod.GET, "/api/events").permitAll()

                        // Admin-only: registrations list for an event (must precede the generic event-detail rule)
                        .requestMatchers(HttpMethod.GET, "/api/events/*/registrations").hasAuthority(ADMIN)

                        .requestMatchers(HttpMethod.GET, "/api/events/*").permitAll()

                        // Admin-only: event lifecycle
                        .requestMatchers(HttpMethod.POST, "/api/events").hasAuthority(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/events/*").hasAuthority(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/events/*/cancellations").hasAuthority(ADMIN)

                        // Participant-or-admin: register/cancel a registration (ownership enforced in controller)
                        .requestMatchers(HttpMethod.POST, "/api/events/*/registrations").hasAnyAuthority(PARTICIPANT, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/events/*/registrations/*").hasAnyAuthority(PARTICIPANT, ADMIN)

                        // Admin-only: participant management
                        .requestMatchers(HttpMethod.POST, "/api/participants").hasAuthority(ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/participants", "/api/participants/*").hasAuthority(ADMIN)

                        // Actuator
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/info", "/actuator/metrics", "/actuator/metrics/**").hasAuthority(ADMIN)

                        // Deny by default for anything not explicitly covered above
                        .anyRequest().denyAll())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
