package com.voyagecraft.auth.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.voyagecraft.auth.entity.User;
import com.voyagecraft.auth.repository.UserRepository;

/**
 * Seeds a default ADMIN account for role-based access control demonstration.
 */
@Configuration
public class DataSeeder {

    @Value("${voyagecraft.admin.seed:false}")
    private boolean seedAdmin;

    @Value("${voyagecraft.admin.email:admin@voyagecraft.com}")
    private String adminEmail;

    @Value("${voyagecraft.admin.password:}")
    private String adminPassword;

    @Bean
    CommandLineRunner seedAdminUser(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (!seedAdmin) return;
            if (adminPassword == null || adminPassword.length() < 12) {
                throw new IllegalStateException("DEMO_ADMIN_PASSWORD must contain at least 12 characters when admin seeding is enabled");
            }
            if (!userRepository.existsByEmail(adminEmail)) {
                User admin = new User(
                        "VoyageCraft Admin",
                        adminEmail,
                        passwordEncoder.encode(adminPassword),
                        "ADMIN"
                );
                userRepository.save(admin);
            }
        };
    }
}

