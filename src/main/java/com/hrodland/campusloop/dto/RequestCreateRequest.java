package com.hrodland.campusloop.dto;

import jakarta.validation.constraints.Size;

public record RequestCreateRequest(@Size(max = 2000) String message) {
}
