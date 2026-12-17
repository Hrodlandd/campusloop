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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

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

    @PostMapping(value = "/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileResponse updateImage(Authentication authentication,
                                       @RequestPart("image") MultipartFile image) {
        return profileService.updateProfileImage(authentication.getName(), image);
    }

    @DeleteMapping("/profile-image")
    public ProfileResponse removeImage(Authentication authentication) {
        return profileService.removeProfileImage(authentication.getName());
    }
}
