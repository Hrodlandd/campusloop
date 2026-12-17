package com.hrodland.campusloop.dto;

import com.hrodland.campusloop.model.UserRole;

import java.time.Instant;

public record AdminUserResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        boolean banned,
        Instant createdAt
) {
}
