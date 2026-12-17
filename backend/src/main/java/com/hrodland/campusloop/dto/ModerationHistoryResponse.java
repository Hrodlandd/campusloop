package com.hrodland.campusloop.dto;

import java.time.Instant;

public record ModerationHistoryResponse(
        Long id,
        Long listingId,
        Long adminId,
        String reason,
        String action,
        Instant createdAt
) {
}
