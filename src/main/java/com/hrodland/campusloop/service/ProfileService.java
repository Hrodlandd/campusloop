package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.ProfileResponse;
import com.hrodland.campusloop.dto.ProfileUpdateRequest;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;

@Service
public class ProfileService {
    private final UserRepository users;
    private final ListingImageStorage imageStorage;

    public ProfileService(UserRepository users, ListingImageStorage imageStorage) {
        this.users = users;
        this.imageStorage = imageStorage;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String email) {
        return toResponse(findUser(email));
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfileById(Long id) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public Path getProfileImage(Long id) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        String filename = user.getProfileImageFilename();
        return filename == null ? null : imageStorage.getProfileImage(filename);
    }

    @Transactional
    public ProfileResponse updateProfile(String email, ProfileUpdateRequest request) {
        AppUser user = findUser(email);
        user.setBio(request.bio() == null || request.bio().isBlank() ? null : request.bio().trim());
        return toResponse(user);
    }

    @Transactional
    public ProfileResponse updateProfileImage(String email, MultipartFile image) {
        AppUser user = findUser(email);
        String previousImage = user.getProfileImageFilename();
        if (image == null || image.isEmpty()) {
            throw new com.hrodland.campusloop.exception.BusinessException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Choose a profile image");
        }
        String newImage = imageStorage.storeProfileImage(image);
        imageStorage.cleanupProfileImageOnRollback(newImage);
        user.setProfileImageFilename(newImage);
        if (previousImage != null) {
            imageStorage.cleanupProfileImageAfterCompletion(previousImage);
        }
        return toResponse(user);
    }

    @Transactional
    public ProfileResponse removeProfileImage(String email) {
        AppUser user = findUser(email);
        String previousImage = user.getProfileImageFilename();
        user.setProfileImageFilename(null);
        imageStorage.cleanupProfileImageAfterCompletion(previousImage);
        return toResponse(user);
    }

    private AppUser findUser(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private ProfileResponse toResponse(AppUser user) {
        return new ProfileResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
                user.getCreatedAt(), user.getBio(), user.getProfileImageFilename() == null
                ? null : "/api/users/" + user.getId() + "/profile-image");
    }
}
