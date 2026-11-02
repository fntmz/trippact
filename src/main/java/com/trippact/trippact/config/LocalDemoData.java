package com.trippact.trippact.config;

import com.trippact.trippact.account.*;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile("local")
public class LocalDemoData {
    @Bean
    ApplicationRunner demoAdmin(UserRepository users, PasswordEncoder passwords) {
        return args -> {
            String email = "admin@trippact.local";
            if (!users.existsByEmail(email)) {
                users.save(new AppUser("Demo Admin", email,
                        passwords.encode("TripPactDemo123!"), AccountRole.ADMIN));
            }
        };
    }
}
