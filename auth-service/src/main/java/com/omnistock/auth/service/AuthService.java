package com.omnistock.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.omnistock.auth.dto.AuthResponse;
import com.omnistock.auth.entity.User;
import com.omnistock.auth.exception.DuplicateUserException;
import com.omnistock.auth.exception.InvalidCredentialsException;
import com.omnistock.auth.repository.UserRepository;

@Service
public class AuthService {

    private static final String DEFAULT_ROLE = "USER";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public User register(String username, String rawPassword) {

        if (userRepository.findByUsername(username) != null) {
            throw new DuplicateUserException(username);
        }

        User user = new User(null, username,
                passwordEncoder.encode(rawPassword), DEFAULT_ROLE);

        return userRepository.save(user);
    }

    public AuthResponse login(String username, String rawPassword) {

        User user = userRepository.findByUsername(username);

        if (user == null
                || !passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new InvalidCredentialsException();
        }

        String role = user.getRole() != null ? user.getRole() : DEFAULT_ROLE;

        return new AuthResponse(
                jwtService.generateToken(username, role),
                "Bearer",
                username,
                role);
    }
}
