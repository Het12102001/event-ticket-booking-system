package com.eventbooking.backend.auth.service;

import com.eventbooking.backend.auth.dto.LoginRequest;
import com.eventbooking.backend.auth.dto.LoginResponse;
import com.eventbooking.backend.auth.dto.RegisterRequest;
import com.eventbooking.backend.exception.DuplicateEmailException;
import com.eventbooking.backend.exception.InvalidCredentialsException;
import com.eventbooking.backend.security.JwtService;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.enums.Role;
import com.eventbooking.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);

        authService = new AuthService(
                userRepository,
                passwordEncoder,
                jwtService);
    }

    @Test
    void shouldRegisterUserSuccessfully() {

        // Arrange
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
        RegisterRequest request = new RegisterRequest(
                "Het",
                "het@example.com",
                "Password123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(true);

        // Act & Assert
        assertThrows(DuplicateEmailException.class,
                () -> authService.register(request));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldLoginWithValidCredentials() {

        // Arrange
        LoginRequest request = new LoginRequest(
                "het@example.com",
                "Password123"
        );

        User user = new User();
        user.setId(1L);
        user.setEmail("het@example.com");
        user.setPassword("encodedPassword");
        user.setRole(Role.USER);

        when(userRepository.findByEmail(request.email()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                request.password(), user.getPassword()))
                .thenReturn(true);

        when(jwtService.generateToken(user.getEmail()))
                .thenReturn("generated-jwt-token");

        // Act
        LoginResponse result = authService.login(request);

        // Assert
        assertNotNull(result);
        assertEquals("generated-jwt-token", result.token());

        verify(userRepository).findByEmail(request.email());

        verify(passwordEncoder).matches(
                request.password(), user.getPassword());
    }

    @Test
    void shouldRejectIncorrectPassword() {

        // Arrange
        LoginRequest request = new LoginRequest(
                "het@example.com", "WrongPassword");

        User user = new User();
        user.setEmail("het@example.com");
        user.setPassword("encodedPassword");

        when(userRepository.findByEmail(request.email()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                request.password(), user.getPassword()))
                .thenReturn(false);

        // Act & Assert
        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(request));

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectNonExistingEmail() {

        // Arrange
        LoginRequest request = new LoginRequest(
                "unknown@example.com", "Password123");

        when(userRepository.findByEmail(request.email()))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(request));

        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldReturnJwtTokenAfterSuccessfulLogin() {

        // Arrange
        LoginRequest request = new LoginRequest(
                "het@example.com", "Password123");

        User user = new User();
        user.setEmail("het@example.com");
        user.setPassword("encodedPassword");

        when(userRepository.findByEmail(request.email()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                request.password(), user.getPassword()))
                .thenReturn(true);

        when(jwtService.generateToken(user.getEmail()))
                .thenReturn("generated-jwt-token");

        // Act
        LoginResponse response = authService.login(request);

        // Assert
        assertEquals("generated-jwt-token", response.token());

        verify(jwtService).generateToken(user.getEmail());
    }
}