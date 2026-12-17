package com.hrodland.campusloop.dto;

import com.hrodland.campusloop.model.ExchangeRequestStatus;

import java.time.Instant;

public record ExchangeRequestResponse(
        Long id,
        Long listingId,
        String listingTitle,
        Long requesterId,
        String requesterName,
        String message,
        ExchangeRequestStatus status,
        boolean ownerConfirmedClosure,
        boolean requesterConfirmedClosure,
        Instant createdAt,
        Instant updatedAt
) {
}
