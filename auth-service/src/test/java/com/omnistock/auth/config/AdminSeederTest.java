package com.omnistock.auth.config;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.omnistock.auth.entity.User;
import com.omnistock.auth.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminSeederTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private AdminSeeder seeder;

    @BeforeEach
    void setUp() {
        seeder = new AdminSeeder(userRepository, encoder, "admin", "Admin@123");
    }

    @Test
    void createsAdminWhenMissing() {
        when(userRepository.findByUsername("admin")).thenReturn(null);

        seeder.run();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("ADMIN", captor.getValue().getRole());
        assertTrue(encoder.matches("Admin@123", captor.getValue().getPassword()));
    }

    @Test
    void doesNothingWhenAdminAlreadyExists() {
        when(userRepository.findByUsername("admin"))
                .thenReturn(new User(1L, "admin", "hash", "ADMIN"));

        seeder.run();

        verify(userRepository, never()).save(any());
    }
}
