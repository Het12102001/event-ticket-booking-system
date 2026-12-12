package com.eventbooking.backend.auth.integration;

import com.eventbooking.backend.TestcontainersConfiguration;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldRegisterUserWithoutAuthentication() throws Exception {

        // Arrange
        String requestBody = """
                {
                    "name": "Het",
                    "email": "integration@example.com",
                    "password": "Password123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email")
                        .value("integration@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());

        // Verify database persistence
        User user = userRepository
                .findByEmail("integration@example.com")
                .orElseThrow();

        assertNotEquals("Password123", user.getPassword());

        assertTrue(passwordEncoder.matches(
                "Password123", user.getPassword()));
    }
}