package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.service.ProfileService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@RequestMapping("/api/users")
public class UserProfileImageController {
    private final ProfileService profiles;

    public UserProfileImageController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/{id}/profile-image")
    public ResponseEntity<FileSystemResource> get(@PathVariable Long id) {
        Path path = profiles.getProfileImage(id);
        if (path == null || !Files.isRegularFile(path)) {
            return ResponseEntity.notFound().build();
        }
        String filename = path.getFileName().toString();
        MediaType mediaType = filename.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).contentType(mediaType)
                .body(new FileSystemResource(path));
    }
}
