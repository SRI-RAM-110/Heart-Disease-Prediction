package com.heartrisk;

import com.heartrisk.entity.User;
import com.heartrisk.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

@SpringBootApplication
@EnableSpringDataWebSupport(pageSerializationMode = PageSerializationMode.VIA_DTO)
public class HeartRiskApplication {

    private static final Logger logger = LoggerFactory.getLogger(HeartRiskApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(HeartRiskApplication.class, args);
    }

    @Bean
    public CommandLineRunner initAdminAccount(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.security.init-admin.enabled:false}") boolean initAdminEnabled,
            @Value("${app.security.init-admin.email:}") String adminEmail,
            @Value("${app.security.init-admin.password:}") String adminPassword,
            @Value("${app.security.init-admin.name:System Administrator}") String adminName) {
        return args -> {
            if (!initAdminEnabled) {
                return;
            }

            if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.length() < 12) {
                logger.warn("Admin initialization enabled, but ADMIN_EMAIL or a strong ADMIN_PASSWORD (>= 12 chars) was not provided. Skipping.");
                return;
            }

            String normalizedEmail = adminEmail.trim().toLowerCase();
            if (!userRepository.existsByEmail(normalizedEmail)) {
                User admin = User.builder()
                        .name(adminName.trim())
                        .email(normalizedEmail)
                        .passwordHash(passwordEncoder.encode(adminPassword))
                        .role("ROLE_ADMIN")
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build();
                userRepository.save(admin);
                logger.info("Initialized administrator account from environment configuration: {}", normalizedEmail);
            }
        };
    }
}
