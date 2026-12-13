package com.eventbooking.backend.security;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// Imported by AuthIntegrationTest to exercise the authentication filter.
@RestController
public class TestProtectedController {

    @GetMapping("/api/test/protected")
    public String protectedEndpoint() {
        return "Authenticated";
    }
}
