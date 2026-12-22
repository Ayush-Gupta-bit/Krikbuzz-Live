package com.krikbuzz.seed;

import com.krikbuzz.auth.AuthService;
import com.krikbuzz.auth.Role;
import com.krikbuzz.auth.UserEntity;
import com.krikbuzz.auth.UserRepository;
import com.krikbuzz.config.AppProperties;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    public static final String DEMO_MATCH_ID = "demo";

    private final UserRepository userRepository;
    private final MatchRepository matchRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public DataSeeder(
            UserRepository userRepository,
            MatchRepository matchRepository,
            PasswordEncoder passwordEncoder,
            AppProperties properties
    ) {
        this.userRepository = userRepository;
        this.matchRepository = matchRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedAdminUser();
        seedDemoMatch();
    }

    private void seedAdminUser() {
        String rawEmail = properties.getAdmin().getEmail();
        String rawPassword = properties.getAdmin().getPassword();
        if (rawEmail == null || rawEmail.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            log.warn("Admin seed credentials not configured; skipping admin seeding");
            return;
        }
        String email = AuthService.normalizeEmail(rawEmail);
        if (!userRepository.existsByEmail(email)) {
            UserEntity admin = new UserEntity(
                    UUID.randomUUID().toString(),
                    email,
                    passwordEncoder.encode(rawPassword),
                    properties.getAdmin().getName(),
                    Role.ADMIN,
                    Instant.now()
            );
            userRepository.save(admin);
            log.info("Seeded admin user: {}", email);
        }
    }

    private void seedDemoMatch() {
        if (!matchRepository.existsById(DEMO_MATCH_ID)) {
            MatchEntity demo = new MatchEntity(
                    DEMO_MATCH_ID,
                    "IND vs AUS - Demo Live T20",
                    "IND",
                    "AUS",
                    "IND",
                    "LIVE",
                    1,
                    20,
                    null,
                    0,
                    0,
                    0,
                    0,
                    Instant.now()
            );
            matchRepository.save(demo);
            log.info("Seeded live demo match: {}", DEMO_MATCH_ID);
        }
    }
}
