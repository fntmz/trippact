package com.trippact.trippact.config;

import com.trippact.trippact.account.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminSeeder {
    @Bean
    CommandLineRunner seedAdmin(
            UserRepository users,
            PasswordEncoder passwords,
            @Value("${ADMIN_EMAIL:}") String email,
            @Value("${ADMIN_PASSWORD:}") String password) {
        return args -> {
            if (email.isBlank() || password.isBlank())
                return;
            String normalizedEmail = RegisterForm.normalizeEmail(email);
            if (!users.existsByEmail(normalizedEmail)) {
                users.save(new AppUser(
                        "Admin",
                        normalizedEmail,
                        passwords.encode(password),
                        AccountRole.ADMIN));
            }
        };
    }
}