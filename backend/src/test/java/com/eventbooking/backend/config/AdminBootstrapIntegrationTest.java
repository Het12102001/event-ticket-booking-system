package com.eventbooking.backend.config;

import com.eventbooking.backend.TestcontainersConfiguration;
import com.eventbooking.backend.auth.dto.LoginRequest;
import com.eventbooking.backend.auth.dto.RegisterRequest;
import com.eventbooking.backend.auth.service.AuthService;
import com.eventbooking.backend.user.enums.Role;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminBootstrapIntegrationTest {

    private static final String ADMIN_EMAIL = "bootstrap-admin@example.test";
    private static final String ADMIN_PASSWORD = "LocalTestAdminPassword123!";

    @Autowired private JdbcClient jdbc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private Validator validator;
    @Autowired private AuthService authService;

    @Test
    void createsAnAdminWithAHashedPasswordAndCanRunAgain() {
        var bootstrap = bootstrap(ADMIN_EMAIL, ADMIN_PASSWORD);
        bootstrap.run(null);

        assertEquals(Role.ADMIN, authService.login(new LoginRequest(ADMIN_EMAIL, ADMIN_PASSWORD)).role());
        String originalHash = storedPassword(ADMIN_EMAIL);
        assertNotEquals(ADMIN_PASSWORD, originalHash);

        bootstrap(ADMIN_EMAIL, "OtherLocalTestPassword123!").run(null);
        assertEquals(originalHash, storedPassword(ADMIN_EMAIL));
    }

    @Test
    void neverPromotesOrOverwritesAnExistingRegularAccount() {
        authService.register(new RegisterRequest("Existing user", ADMIN_EMAIL, "LocalUserPassword123!"));
        String originalHash = storedPassword(ADMIN_EMAIL);
        bootstrap(ADMIN_EMAIL, ADMIN_PASSWORD).run(null);

        assertEquals("USER", jdbc.sql("SELECT role FROM users WHERE email = :email")
                .param("email", ADMIN_EMAIL).query(String.class).single());
        assertEquals(originalHash, storedPassword(ADMIN_EMAIL));
    }

    @Test
    void skipsSetupWhenDisabledOrCredentialsAreIncompleteOrInvalid() {
        bootstrap("", "").run(null);
        bootstrap(ADMIN_EMAIL, "").run(null);
        bootstrap(ADMIN_EMAIL, "weak").run(null);
        bootstrap("not-an-email", ADMIN_PASSWORD).run(null);
        bootstrap(ADMIN_EMAIL, "🙂".repeat(19)).run(null);

        assertEquals(0, jdbc.sql("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")
                .query(Integer.class).single());
    }

    private AdminBootstrap bootstrap(String email, String password) {
        return new AdminBootstrap(jdbc, passwordEncoder, validator, email, password);
    }

    private String storedPassword(String email) {
        return jdbc.sql("SELECT password FROM users WHERE email = :email")
                .param("email", email).query(String.class).single();
    }
}
