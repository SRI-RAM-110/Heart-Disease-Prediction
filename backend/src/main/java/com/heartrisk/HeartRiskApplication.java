package com.heartrisk;

import com.heartrisk.entity.User;
import com.heartrisk.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    public CommandLineRunner initDefaultAccounts(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            // Seed Admin Account if not present
            if (!userRepository.existsByEmail("admin@heartrisk.com")) {
                User admin = User.builder()
                        .name("System Administrator")
                        .email("admin@heartrisk.com")
                        .passwordHash(passwordEncoder.encode("Admin@12345"))
                        .role("ROLE_ADMIN")
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build();
                userRepository.save(admin);
                logger.info("Initialized default administrator account: admin@heartrisk.com");
            }

            // Seed Demo User Account if not present
            if (!userRepository.existsByEmail("user@heartrisk.com")) {
                User demoUser = User.builder()
                        .name("Clinical Reviewer")
                        .email("user@heartrisk.com")
                        .passwordHash(passwordEncoder.encode("User@12345"))
                        .role("ROLE_USER")
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build();
                userRepository.save(demoUser);
                logger.info("Initialized default demo user account: user@heartrisk.com");
            }
        };
    }
}
