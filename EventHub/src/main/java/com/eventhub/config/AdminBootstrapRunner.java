package com.eventhub.config;

import com.eventhub.domain.UserAccount;
import com.eventhub.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminBootstrapProperties properties;
    private final Clock clock;

    public AdminBootstrapRunner(UserAccountRepository userAccountRepository,
                                 PasswordEncoder passwordEncoder,
                                 AdminBootstrapProperties properties,
                                 Clock clock) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }
        if (userAccountRepository.existsByEmailIgnoreCase(properties.getEmail())) {
            log.info("Admin bootstrap skipped: account already present for configured email.");
            return;
        }
        UserAccount admin = UserAccount.createAdmin(
                properties.getEmail(),
                passwordEncoder.encode(properties.getPassword()),
                Instant.now(clock));
        userAccountRepository.save(admin);
        log.info("Bootstrapped initial EVENT_ADMIN account (email only, no credentials logged).");
    }
}
