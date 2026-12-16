package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.dto.ProfileResponse;
import com.hrodland.campusloop.dto.ProfileUpdateRequest;
import com.hrodland.campusloop.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
public class ProfileController {
    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ProfileResponse get(Authentication authentication) {
        return profileService.getProfile(authentication.getName());
    }

    @PatchMapping
    public ProfileResponse update(Authentication authentication, @Valid @RequestBody ProfileUpdateRequest request) {
        return profileService.updateProfile(authentication.getName(), request);
    }
}
