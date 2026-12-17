package com.hrodland.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ModerationDeleteRequest(
        @NotBlank @Size(max = 1000) String reason
) {
}
