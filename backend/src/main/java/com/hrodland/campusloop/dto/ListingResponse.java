package com.hrodland.campusloop.dto;

import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record ListingResponse(
        Long id,
        String title,
        String description,
        ListingCategory category,
        ItemCondition condition,
        TransactionType transactionType,
        BigDecimal price,
        String imageUrl,
        ListingStatus status,
        Long ownerId,
        String ownerName,
        Instant createdAt,
        Instant deletedAt
) {
}
