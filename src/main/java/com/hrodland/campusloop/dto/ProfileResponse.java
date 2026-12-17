package com.hrodland.campusloop.dto;

import com.hrodland.campusloop.model.UserRole;

import java.time.Instant;

public record ProfileResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        Instant createdAt,
        String bio,
        String profileImageUrl
) {
}
