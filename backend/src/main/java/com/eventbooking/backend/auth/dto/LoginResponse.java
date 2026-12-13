package com.eventbooking.backend.auth.dto;

import com.eventbooking.backend.user.enums.Role;

public record LoginResponse(
        String token,
        Role role
) {
}
