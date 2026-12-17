package com.hrodland.campusloop.service;

import com.hrodland.campusloop.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import net.coobird.thumbnailator.Thumbnails;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Semaphore;

@Service
public class ListingImageStorage {
    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 20_000_000;
    private static final int MAX_IMAGE_DIMENSION = 8_000;
    private static final int LISTING_MAX_SIDE = 1_600;
    private static final int PROFILE_MAX_SIDE = 512;
    private static final System.Logger LOGGER = System.getLogger(ListingImageStorage.class.getName());
    private static final Semaphore IMAGE_PROCESSING_SLOTS = new Semaphore(2);

    private final Path location;
    private final Path profileLocation;

    @Autowired
    public ListingImageStorage(@Value("${app.upload.dir:${user.home}/.campusloop/uploads}") String directory,
                               @Value("${app.profile-image.dir:${user.home}/.campusloop/profile-uploads}") String profileDirectory,
                               Environment environment) {
        boolean production = environment.matchesProfiles("prod");
        String configuredListingDirectory = directory.isBlank()
                ? Path.of(System.getProperty("user.home"), ".campusloop", "uploads").toString()
                : directory;
        String configuredProfileDirectory = profileDirectory.isBlank()
                ? Path.of(System.getProperty("user.home"), ".campusloop", "profile-uploads").toString()
                : profileDirectory;
        Path listingPath = Path.of(configuredListingDirectory);
        Path profilePath = Path.of(configuredProfileDirectory);
        if (production && (directory.isBlank() || profileDirectory.isBlank()
                || !listingPath.isAbsolute() || !profilePath.isAbsolute())) {
            throw new IllegalStateException("Production upload directories must be absolute paths");
        }
        location = listingPath.toAbsolutePath().normalize();
        profileLocation = profilePath.toAbsolutePath().normalize();
        try {
            Files.createDirectories(location);
            Files.createDirectories(profileLocation);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to create image storage directories", exception);
        }
    }

    public ListingImageStorage(String directory) {
        this(directory, Path.of(directory).resolveSibling("profile-uploads").toString(), new StandardEnvironment());
    }

    public ListingImageStorage(String directory, String profileDirectory) {
        this(directory, profileDirectory, new StandardEnvironment());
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
            NormalizedImage image = normalize(upload.getBytes(), LISTING_MAX_SIDE);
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
            NormalizedImage image = normalize(upload.getBytes(), PROFILE_MAX_SIDE);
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

    private NormalizedImage normalize(byte[] bytes, int maxSide) {
        if (!IMAGE_PROCESSING_SLOTS.tryAcquire()) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Image processing is busy; try again shortly");
        }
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
                String normalizedFormat = format.equals("png") ? "png" : "jpg";
                double scale = Math.min(1d, (double) maxSide / Math.max(width, height));
                try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    Thumbnails.of(new ByteArrayInputStream(bytes))
                            .scale(scale)
                            .useExifOrientation(true)
                            .outputFormat(normalizedFormat)
                            .toOutputStream(output);
                    return new NormalizedImage(output.toByteArray(), normalizedFormat);
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw invalidImage();
        } finally {
            IMAGE_PROCESSING_SLOTS.release();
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
