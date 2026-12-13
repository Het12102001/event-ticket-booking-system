package com.eventbooking.backend.auth.controller;
import com.eventbooking.backend.exception.InvalidCredentialsException;
import com.eventbooking.backend.auth.dto.LoginRequest;
import com.eventbooking.backend.auth.dto.LoginResponse;
import com.eventbooking.backend.auth.dto.RegisterRequest;
import com.eventbooking.backend.auth.service.AuthService;
import com.eventbooking.backend.exception.DuplicateEmailException;
import com.eventbooking.backend.exception.GlobalExceptionHandler;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest {

    private MockMvc mockMvc;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthController(authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldRegisterUserSuccessfully() throws Exception {

        // Arrange
        User user = new User();
        user.setId(1L);
        user.setName("Het");
        user.setEmail("het@example.com");
        user.setPassword("encodedPassword");
        user.setRole(Role.USER);

        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(user);

        String requestBody = """
                {
                    "name": "Het",
                    "email": "het@example.com",
                    "password": "Password123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Het"))
                .andExpect(jsonPath("$.email").value("het@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());

        verify(authService).register(any(RegisterRequest.class));
    }

    @Test
    void shouldRejectInvalidEmail() throws Exception {

        // Arrange
        String requestBody = """
                {
                    "name": "Het",
                    "email": "invalid-email",
                    "password": "Password123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void shouldRejectEmptyName() throws Exception {

        // Arrange
        String requestBody = """
                {
                    "name": "",
                    "email": "het@example.com",
                    "password": "Password123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void shouldRejectShortPassword() throws Exception {

        // Arrange
        String requestBody = """
                {
                    "name": "Het",
                    "email": "het@example.com",
                    "password": "123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void shouldReturnConflictForDuplicateEmail() throws Exception {

        // Arrange
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new DuplicateEmailException(
                        "Email already exists"));

        String requestBody = """
                {
                    "name": "Het",
                    "email": "het@example.com",
                    "password": "Password123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Email already exists"));
    }

    @Test
    void shouldLoginSuccessfully() throws Exception {

        // Arrange
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new LoginResponse("generated-jwt-token", Role.USER));

        String requestBody = """
                {
                    "email": "het@example.com",
                    "password": "Password123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token")
                        .value("generated-jwt-token"));

        verify(authService).login(any(LoginRequest.class));
    }

    @Test
    void shouldRejectInvalidCredentials() throws Exception {

        // Arrange
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new InvalidCredentialsException(
                        "Invalid credentials"));

        String requestBody = """
            {
                "email": "het@example.com",
                "password": "WrongPassword"
            }
            """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value("Invalid credentials"));
    }
}
