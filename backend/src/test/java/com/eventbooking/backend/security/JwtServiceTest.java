package com.eventbooking.backend.security;

import org.junit.jupiter.api.Test;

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
}