package com.homeinspection.auth;

import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import com.homeinspection.users.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PrefixedIdGenerator idGenerator;
    private final AuthProperties properties;

    public AdminSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PrefixedIdGenerator idGenerator,
            AuthProperties properties
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.idGenerator = idGenerator;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(UserRole.ADMIN)) {
            return;
        }
        AuthProperties.SeedAdmin seed = properties.seedAdmin();
        if (seed == null || seed.email() == null || seed.email().isBlank()
                || seed.password() == null || seed.password().isBlank()) {
            log.warn("Skipping initial admin seed: app.auth.seed-admin credentials are not configured");
            return;
        }
        String normalizedEmail = seed.email().trim().toLowerCase(Locale.ROOT);
        String name = (seed.name() == null || seed.name().isBlank()) ? "System Admin" : seed.name().trim();
        Instant now = Instant.now();

        UserEntity admin = new UserEntity(
                idGenerator.generate(IdPrefix.USR),
                name,
                normalizedEmail,
                passwordEncoder.encode(seed.password()),
                null,
                null,
                UserRole.ADMIN,
                true,
                false,
                now
        );
        userRepository.save(admin);
        log.info("Seeded initial ADMIN account id={} email={}", admin.getId(), admin.getEmail());
    }
}
