package com.omnistock.auth.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.omnistock.auth.entity.User;
import com.omnistock.auth.repository.UserRepository;

/**
 * Creates a default ADMIN account on first start so that role-based access
 * (DELETE operations) can be demonstrated. Public registration only ever
 * creates USER accounts.
 */
@Component
public class AdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminPassword;

    public AdminSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${auth.admin.username:admin}") String adminUsername,
            @Value("${auth.admin.password:Admin@123}") String adminPassword) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        if (userRepository.findByUsername(adminUsername) == null) {
            userRepository.save(
                    new User(null, adminUsername, passwordEncoder.encode(adminPassword), "ADMIN"));
            log.info("Default admin user '{}' created", adminUsername);
        }
    }
}
