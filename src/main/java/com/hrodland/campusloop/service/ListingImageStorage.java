package com.hrodland.campusloop.service;

import com.hrodland.campusloop.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

@Service
public class ListingImageStorage {
    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 20_000_000;
    private static final int MAX_IMAGE_DIMENSION = 8_000;
    private static final System.Logger LOGGER = System.getLogger(ListingImageStorage.class.getName());

    private final Path location;
    private final Path profileLocation;

    @Autowired
    public ListingImageStorage(@Value("${app.upload.dir:uploads}") String directory,
                               @Value("${app.profile-image.dir:profile-uploads}") String profileDirectory) {
        location = Path.of(directory).toAbsolutePath().normalize();
        profileLocation = Path.of(profileDirectory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(location);
            Files.createDirectories(profileLocation);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to create image storage directories", exception);
        }
    }

    public ListingImageStorage(String directory) {
        this(directory, "profile-uploads");
    }

    public Path getLocation() {
        return location;
    }

    public String store(MultipartFile upload) {
        if (upload == null || upload.isEmpty()) {
            return null;
        }
        if (upload.getSize() > MAX_IMAGE_SIZE) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Image must be 5 MB or smaller");
        }
        try {
            NormalizedImage image = normalize(upload.getBytes());
            String filename = UUID.randomUUID() + "." + image.extension();
            Files.write(location.resolve(filename), image.bytes());
            return "/uploads/" + filename;
        } catch (BusinessException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to store listing image", exception);
        }
    }

    public String storeProfileImage(MultipartFile upload) {
        if (upload == null || upload.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Choose a profile image");
        }
        if (upload.getSize() > MAX_IMAGE_SIZE) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Image must be 5 MB or smaller");
        }
        try {
            NormalizedImage image = normalize(upload.getBytes());
            String filename = UUID.randomUUID() + "." + image.extension();
            Files.write(profileLocation.resolve(filename), image.bytes());
            return filename;
        } catch (BusinessException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to store profile image", exception);
        }
    }

    public Path getProfileImage(String filename) {
        if (!isProfileImage(filename)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Profile image not found");
        }
        Path image = profileLocation.resolve(filename).normalize();
        if (!image.startsWith(profileLocation)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Profile image not found");
        }
        return image;
    }

    public void cleanupAfterCompletion(String imageUrl) {
        if (!isManagedImage(imageUrl)) {
            return;
        }
        Runnable cleanup = () -> deleteManagedImage(imageUrl);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            cleanup.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                cleanup.run();
            }
        });
    }

    public void cleanupUploadOnRollback(String imageUrl) {
        if (!isManagedImage(imageUrl) || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteManagedImage(imageUrl);
                }
            }
        });
    }

    public void cleanupProfileImageAfterCompletion(String filename) {
        if (!isProfileImage(filename)) {
            return;
        }
        Runnable cleanup = () -> deleteProfileImage(filename);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            cleanup.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                cleanup.run();
            }
        });
    }

    public void cleanupProfileImageOnRollback(String filename) {
        if (!isProfileImage(filename) || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteProfileImage(filename);
                }
            }
        });
    }

    private NormalizedImage normalize(byte[] bytes) {
        try (ByteArrayInputStream input = new ByteArrayInputStream(bytes);
             var imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) {
                throw invalidImage();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw invalidImage();
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("png") && !format.equals("jpeg") && !format.equals("jpg")) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "Only PNG and JPEG images are supported");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "Image dimensions are too large");
                }
                BufferedImage decoded = reader.read(0);
                String normalizedFormat = format.equals("png") ? "png" : "jpg";
                try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    if (!ImageIO.write(decoded, normalizedFormat, output)) {
                        throw invalidImage();
                    }
                    return new NormalizedImage(output.toByteArray(), normalizedFormat);
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw invalidImage();
        }
    }

    private BusinessException invalidImage() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid PNG or JPEG image");
    }

    private boolean isManagedImage(String imageUrl) {
        return imageUrl != null && imageUrl.matches("^/uploads/[0-9a-fA-F-]{36}\\.(png|jpg)$");
    }

    private boolean isProfileImage(String filename) {
        return filename != null && filename.matches("^[0-9a-fA-F-]{36}\\.(png|jpg)$");
    }

    private void deleteProfileImage(String filename) {
        if (!isProfileImage(filename)) {
            return;
        }
        try {
            Files.deleteIfExists(getProfileImage(filename));
        } catch (IOException exception) {
            LOGGER.log(System.Logger.Level.ERROR, "Unable to remove profile image " + filename, exception);
        }
    }

    private void deleteManagedImage(String imageUrl) {
        if (!isManagedImage(imageUrl)) {
            return;
        }
        Path image = location.resolve(imageUrl.substring("/uploads/".length())).normalize();
        if (!image.startsWith(location)) {
            return;
        }
        try {
            Files.deleteIfExists(image);
        } catch (IOException exception) {
            LOGGER.log(System.Logger.Level.ERROR, "Unable to remove listing image " + image, exception);
        }
    }

    private record NormalizedImage(byte[] bytes, String extension) {
    }
}
