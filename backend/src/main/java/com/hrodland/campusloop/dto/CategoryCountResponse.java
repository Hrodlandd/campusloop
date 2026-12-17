package com.hrodland.campusloop.dto;

import com.hrodland.campusloop.model.ListingCategory;

public record CategoryCountResponse(ListingCategory category, long count) {
}
