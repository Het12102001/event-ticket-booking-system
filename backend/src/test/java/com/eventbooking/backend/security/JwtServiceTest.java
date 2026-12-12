package com.eventbooking.backend.security;

import org.junit.jupiter.api.Test;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    @Test
    void shouldGenerateToken() {

        // Arrange - test-only secret
        String secret = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
        long expiration = 3600000L;

        JwtService jwtService = new JwtService(secret, expiration);

        // Act
        String token = jwtService.generateToken("het@example.com");

        // Assert
        assertNotNull(token);
        assertFalse(token.isBlank());
        assertEquals(3, token.split("\\.").length);
    }

    @Test
    void shouldExtractEmailFromToken() {

        // Arrange
        String secret = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
        long expiration = 3600000L;

        JwtService jwtService = new JwtService(secret, expiration);

        String token = jwtService.generateToken("het@example.com");

        // Act
        String email = jwtService.extractEmail(token);

        // Assert
        assertEquals("het@example.com", email);
    }

    @Test
    void shouldRejectInvalidSignature() {

        String secret = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
        String differentSecret = "YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODk=";

        JwtService jwtService = new JwtService(secret, 3600000L);

        JwtService anotherService =
                new JwtService(differentSecret, 3600000L);

        String token = anotherService.generateToken("het@example.com");

        assertThrows(SignatureException.class,
                () -> jwtService.extractEmail(token));
    }

    @Test
    void shouldRejectExpiredToken() {

        String secret = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

        JwtService jwtService = new JwtService(secret, -60000L);

        String token = jwtService.generateToken("het@example.com");

        assertThrows(ExpiredJwtException.class,
                () -> jwtService.extractEmail(token));
    }
}