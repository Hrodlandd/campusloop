package com.hrodland.campusloop.dto;

import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @Size(max = 500) String bio
) {
}
