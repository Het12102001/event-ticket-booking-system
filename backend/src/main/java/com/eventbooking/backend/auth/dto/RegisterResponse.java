package com.eventbooking.backend.auth.dto;

import com.eventbooking.backend.user.enums.Role;

public record RegisterResponse(
        Long id,
        String name,
        String email,
        Role role
) {}