package com.omnistock.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.omnistock.auth.dto.AuthResponse;
import com.omnistock.auth.entity.User;
import com.omnistock.auth.exception.DuplicateUserException;
import com.omnistock.auth.exception.InvalidCredentialsException;
import com.omnistock.auth.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtService jwtService =
            new JwtService("OmniStockSecretKeyForJwtAuthentication2026", 3_600_000);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    // ---------- register ----------

    @Test
    void registerStoresHashedPasswordAndUserRole() {
        when(userRepository.findByUsername("alice")).thenReturn(null);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = authService.register("alice", "secret123");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("alice", saved.getUsername());
        assertEquals("USER", captor.getValue().getRole());
        assertNotEquals("secret123", captor.getValue().getPassword());
        assertEquals(true, passwordEncoder.matches("secret123", captor.getValue().getPassword()));
    }

    @Test
    void registerDuplicateUsernameThrowsAndDoesNotSave() {
        when(userRepository.findByUsername("alice"))
                .thenReturn(new User(1L, "alice", "hash", "USER"));

        assertThrows(DuplicateUserException.class,
                () -> authService.register("alice", "secret123"));

        verify(userRepository, never()).save(any());
    }

    // ---------- login ----------

    @Test
    void loginWithCorrectPasswordReturnsValidToken() {
        User user = new User(1L, "alice", passwordEncoder.encode("secret123"), "ADMIN");
        when(userRepository.findByUsername("alice")).thenReturn(user);

        AuthResponse response = authService.login("alice", "secret123");

        assertEquals("Bearer", response.tokenType());
        assertEquals("ADMIN", response.role());
        assertEquals("alice", jwtService.parseToken(response.token()).getSubject());
    }

    @Test
    void loginWithWrongPasswordThrows() {
        User user = new User(1L, "alice", passwordEncoder.encode("secret123"), "USER");
        when(userRepository.findByUsername("alice")).thenReturn(user);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login("alice", "wrong-password"));
    }

    @Test
    void loginWithUnknownUserThrows() {
        when(userRepository.findByUsername("ghost")).thenReturn(null);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login("ghost", "whatever"));
    }

    @Test
    void loginForLegacyUserWithoutRoleDefaultsToUser() {
        User user = new User(1L, "old", passwordEncoder.encode("secret123"), null);
        when(userRepository.findByUsername("old")).thenReturn(user);

        assertEquals("USER", authService.login("old", "secret123").role());
    }
}
