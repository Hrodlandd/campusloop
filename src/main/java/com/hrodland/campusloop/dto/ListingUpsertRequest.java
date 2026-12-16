package com.hrodland.campusloop.dto;

import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ListingUpsertRequest(
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 5000) String description,
        @NotNull ListingCategory category,
        @NotNull ItemCondition condition,
        @NotNull TransactionType transactionType,
        @DecimalMin(value = "0.00") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @Size(max = 2048) @Pattern(
                regexp = "^(https?://[^\\s]+|/uploads/[0-9a-fA-F-]{36}\\.(png|jpg))?$",
                message = "must be an HTTP(S) URL or a stored listing image path")
        String imageUrl
) {
}
