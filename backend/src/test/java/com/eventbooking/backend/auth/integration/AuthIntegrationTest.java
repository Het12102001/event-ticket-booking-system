package com.eventbooking.backend.auth.integration;

import com.eventbooking.backend.TestcontainersConfiguration;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.enums.Role;
import com.eventbooking.backend.user.repository.UserRepository;
import com.eventbooking.backend.security.JwtService;
import com.eventbooking.backend.security.TestProtectedController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import({
        TestcontainersConfiguration.class,
        TestProtectedController.class
})
@Transactional
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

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

    @Test
    void shouldLoginWithoutAuthentication() throws Exception {

        // Arrange
        String registerBody = """
                {
                    "name": "Login User",
                    "email": "login@example.com",
                    "password": "Password123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated());

        String loginBody = """
                {
                    "email": "login@example.com",
                    "password": "Password123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void shouldAccessProtectedEndpointWithValidToken() throws Exception {

        // Arrange
        String registerBody = """
                {
                    "name": "JWT User",
                    "email": "jwt@example.com",
                    "password": "Password123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated());

        String token = jwtService.generateToken("jwt@example.com");

        // Act & Assert
        mockMvc.perform(get("/api/test/protected")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("Authenticated"));
    }

    @Test
    void shouldRejectProtectedEndpointWithoutToken() throws Exception {

        // Act & Assert
        mockMvc.perform(get("/api/test/protected"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectProtectedEndpointWithInvalidToken() throws Exception {
        mockMvc.perform(get("/api/test/protected")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectUserFromAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/test/admin")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(Role.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminToAccessAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/test/admin")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(content().string("Admin"));
    }

    private String bearerTokenFor(Role role) throws Exception {
        String email = "role@example.com";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Role Test User",
                                    "email": "role@example.com",
                                    "password": "Password123"
                                }
                                """))
                .andExpect(status().isCreated());
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setRole(role);
        return "Bearer " + jwtService.generateToken(email);
    }
}
