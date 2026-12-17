package com.hrodland.campusloop.service;

import com.hrodland.campusloop.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ListingImageStorageTests {
    @TempDir
    Path tempDirectory;

    @Test
    void storesNormalizedPngWithGeneratedName() throws IOException {
        ListingImageStorage storage = new ListingImageStorage(tempDirectory.toString());
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", imageBytes);

        String imageUrl = storage.store(new MockMultipartFile(
                "image", "../../unsafe.png", "image/png", imageBytes.toByteArray()));

        assertThat(imageUrl).matches("/uploads/[0-9a-fA-F-]{36}\\.png");
        assertThat(Files.exists(tempDirectory.resolve(imageUrl.substring("/uploads/".length())))).isTrue();
    }

    @Test
    void rejectsNonImageFiles() {
        ListingImageStorage storage = new ListingImageStorage(tempDirectory.toString());

        assertThatThrownBy(() -> storage.store(new MockMultipartFile(
                "image", "photo.svg", "image/svg+xml", "<svg/>".getBytes())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("valid PNG or JPEG");
    }

    @Test
    void profileImagesAreStoredOutsideThePublicListingImageDirectory() throws IOException {
        ListingImageStorage storage = new ListingImageStorage(tempDirectory.resolve("listings").toString(),
                tempDirectory.resolve("profiles").toString());
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", imageBytes);

        String filename = storage.storeProfileImage(new MockMultipartFile(
                "image", "avatar.png", "image/png", imageBytes.toByteArray()));

        assertThat(storage.getProfileImage(filename)).exists();
        assertThat(storage.getProfileImage(filename)).isNotEqualTo(storage.getLocation().resolve(filename));
    }
}
