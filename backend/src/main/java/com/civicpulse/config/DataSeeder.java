package com.civicpulse.config;

import com.civicpulse.model.Role;
import com.civicpulse.model.User;
import com.civicpulse.repo.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataSeeder {
    @Bean
    CommandLineRunner seed(UserRepository users, PasswordEncoder enc) {
        return args -> {
            create(users, enc, "City Admin", "admin@civicpulse.dev", "admin123", Role.ADMIN);
            create(users, enc, "Field Worker", "worker@civicpulse.dev", "worker123", Role.WORKER);
        };
    }

    private void create(UserRepository users, PasswordEncoder enc, String name, String email, String pw, Role role) {
        if (users.existsByEmail(email)) return;
        User u = new User();
        u.setName(name); u.setEmail(email); u.setPasswordHash(enc.encode(pw)); u.setRole(role);
        users.save(u);
    }
}
