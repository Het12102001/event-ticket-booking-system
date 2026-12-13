package com.eventbooking.backend.config;

import com.eventbooking.backend.auth.dto.RegisterRequest;
import com.eventbooking.backend.user.enums.Role;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final JdbcClient jdbc;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;
    private final String email;
    private final String password;

    AdminBootstrap(JdbcClient jdbc, PasswordEncoder passwordEncoder, Validator validator,
                   @Value("${GATEPASS_BOOTSTRAP_ADMIN_EMAIL:}") String email,
                   @Value("${GATEPASS_BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.validator = validator;
        this.email = email.strip();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isEmpty() && password.isEmpty()) {
            return;
        }
        if (email.length() > 255 || !validator.validateValue(RegisterRequest.class, "email", email).isEmpty()
                || password.isBlank() || password.length() < 16
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            log.warn("Admin setup skipped: use a valid email and a password of at least 16 characters and at most 72 UTF-8 bytes.");
            return;
        }

        int created = jdbc.sql("""
                INSERT INTO users (name, email, password, role, created_at)
                VALUES ('Gatepass Admin', :email, :password, :role, CURRENT_TIMESTAMP)
                ON CONFLICT (email) DO NOTHING
                """)
                .param("email", email)
                .param("password", passwordEncoder.encode(password))
                .param("role", Role.ADMIN.name())
                .update();
        if (created == 1) {
            log.info("Admin setup created an account. Remove the bootstrap environment variables.");
        } else {
            log.info("Admin setup skipped because an account already uses the configured email.");
        }
    }
}
