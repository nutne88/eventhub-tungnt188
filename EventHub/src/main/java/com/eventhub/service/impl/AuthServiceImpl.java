package com.eventhub.service.impl;

import com.eventhub.domain.Participant;
import com.eventhub.domain.UserAccount;
import com.eventhub.dto.auth.LoginRequest;
import com.eventhub.dto.auth.LoginResponse;
import com.eventhub.dto.auth.RegisterRequest;
import com.eventhub.dto.auth.RegisterResponse;
import com.eventhub.exception.DuplicateEmailException;
import com.eventhub.repository.ParticipantRepository;
import com.eventhub.repository.UserAccountRepository;
import com.eventhub.security.JwtService;
import com.eventhub.service.AuthService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserAccountRepository userAccountRepository;
    private final ParticipantRepository participantRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthServiceImpl(UserAccountRepository userAccountRepository,
                            ParticipantRepository participantRepository,
                            PasswordEncoder passwordEncoder,
                            AuthenticationManager authenticationManager,
                            JwtService jwtService,
                            Clock clock) {
        this.userAccountRepository = userAccountRepository;
        this.participantRepository = participantRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        // Public registration always creates PARTICIPANT; RegisterRequest has no role
        // field at all, so there is nothing here for a client to escalate.
        if (userAccountRepository.existsByEmailIgnoreCase(request.email())
                || participantRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateEmailException("an account with email " + request.email() + " already exists");
        }

        Instant now = Instant.now(clock);
        Participant participant = participantRepository.save(
                Participant.create(request.fullName(), request.email(), now));

        String passwordHash = passwordEncoder.encode(request.password());
        UserAccount account = userAccountRepository.save(
                UserAccount.createParticipant(request.email(), passwordHash, participant, now));

        return new RegisterResponse(account.getId(), account.getEmail(), account.getRole().name(), participant.getId());
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        // Delegates the actual credential comparison to AuthenticationManager ->
        // DaoAuthenticationProvider -> CustomUserDetailsService + PasswordEncoder.
        // Never compares password strings manually.
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password()));

        UserAccount account = userAccountRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new IllegalStateException("account vanished after successful authentication"));

        String token = jwtService.generateToken(account);
        return LoginResponse.bearer(token, jwtService.getExpirationSeconds());
    }
}
