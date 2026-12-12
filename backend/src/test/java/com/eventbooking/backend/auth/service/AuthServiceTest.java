package com.eventbooking.backend.auth.service;

import com.eventbooking.backend.auth.dto.RegisterRequest;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.enums.Role;
import com.eventbooking.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    @Test
    void shouldRegisterUserSuccessfully() {

        // Arrange
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

        AuthService authService =
                new AuthService(userRepository, passwordEncoder);

        RegisterRequest request = new RegisterRequest(
                "Het",
                "het@example.com",
                "Password123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(false);

        when(passwordEncoder.encode(request.password()))
                .thenReturn("encodedPassword");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        User result = authService.register(request);

        // Assert
        assertNotNull(result);
        assertEquals("Het", result.getName());
        assertEquals("het@example.com", result.getEmail());
        assertEquals("encodedPassword", result.getPassword());
        assertEquals(Role.USER, result.getRole());

        verify(userRepository).save(any(User.class));
        verify(passwordEncoder).encode(request.password());
    }

    @Test
    void shouldRejectDuplicateEmail() {

        // Arrange
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

        AuthService authService =
                new AuthService(userRepository, passwordEncoder);

        RegisterRequest request = new RegisterRequest(
                "Het",
                "het@example.com",
                "Password123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(true);

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> authService.register(request));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }
}