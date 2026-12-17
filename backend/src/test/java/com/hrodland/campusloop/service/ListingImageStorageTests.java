package com.hrodland.campusloop.service;

import com.hrodland.campusloop.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;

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

    @Test
    void resizesListingAndProfileImagesToTheirMaximumSideLengths() throws IOException {
        ListingImageStorage storage = new ListingImageStorage(tempDirectory.resolve("listings").toString(),
                tempDirectory.resolve("profiles").toString());
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2000, 1000, BufferedImage.TYPE_INT_RGB), "png", imageBytes);
        MockMultipartFile upload = new MockMultipartFile("image", "large.png", "image/png", imageBytes.toByteArray());

        String listingUrl = storage.store(upload);
        String profileFilename = storage.storeProfileImage(upload);

        BufferedImage listingImage = ImageIO.read(storage.getLocation()
                .resolve(listingUrl.substring("/uploads/".length())).toFile());
        BufferedImage profileImage = ImageIO.read(storage.getProfileImage(profileFilename).toFile());
        assertThat(listingImage.getWidth()).isEqualTo(1600);
        assertThat(listingImage.getHeight()).isEqualTo(800);
        assertThat(profileImage.getWidth()).isEqualTo(512);
        assertThat(profileImage.getHeight()).isEqualTo(256);
    }

    @Test
    void productionStorageRequiresAbsoluteDirectories() {
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");

        assertThatThrownBy(() -> new ListingImageStorage("relative-listings", "relative-profiles", production))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("absolute paths");
        assertThatThrownBy(() -> new ListingImageStorage("", "", production))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("absolute paths");
    }

    @Test
    void appliesExifOrientationBeforeSavingJpeg() throws IOException {
        ListingImageStorage storage = new ListingImageStorage(tempDirectory.toString());
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB), "jpg", encoded);
        byte[] jpeg = encoded.toByteArray();
        byte[] orientation = HexFormat.of().parseHex(
                "FFE1002245786966000049492A0008000000010012010300010000000600000000000000");
        ByteArrayOutputStream withExif = new ByteArrayOutputStream();
        withExif.write(jpeg, 0, 2);
        withExif.write(orientation);
        withExif.write(jpeg, 2, jpeg.length - 2);

        String imageUrl = storage.store(new MockMultipartFile(
                "image", "rotated.jpg", "image/jpeg", withExif.toByteArray()));
        BufferedImage saved = ImageIO.read(storage.getLocation()
                .resolve(imageUrl.substring("/uploads/".length())).toFile());

        assertThat(saved.getWidth()).isEqualTo(3);
        assertThat(saved.getHeight()).isEqualTo(2);
    }
}
