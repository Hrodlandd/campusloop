package com.hrodland.campusloop.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Email @Size(max = 254)
        @Pattern(regexp = "(?i)^[^@\\s]+@iitu\\.edu\\.kz$", message = "must use an @iitu.edu.kz university email")
        String email,
        @NotBlank @Size(min = 8, max = 72) @PasswordByteSize String password
) {
}
