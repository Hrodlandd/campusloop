package com.hrodland.campusloop.dto;

import java.time.Instant;

public record AuthResponse(String accessToken, String tokenType, Instant expiresAt, ProfileResponse user) {
}
