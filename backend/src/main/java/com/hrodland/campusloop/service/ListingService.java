package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.dto.CategoryCountResponse;
import com.hrodland.campusloop.dto.ListingUpsertRequest;
import com.hrodland.campusloop.dto.ModerationHistoryResponse;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.Listing;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingModerationHistory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.ListingRepository;
import com.hrodland.campusloop.repository.ListingModerationHistoryRepository;
import com.hrodland.campusloop.repository.FollowedListingRepository;
import com.hrodland.campusloop.repository.ExchangeRequestRepository;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;

@Service
public class ListingService {
    private final ListingRepository listings;
    private final UserRepository users;
    private final ListingModerationHistoryRepository moderationHistory;
    private final FollowedListingRepository followedListings;
    private final ExchangeRequestRepository requests;
    private final ListingImageStorage imageStorage;

    public ListingService(ListingRepository listings, UserRepository users,
                          ListingModerationHistoryRepository moderationHistory,
                          FollowedListingRepository followedListings, ExchangeRequestRepository requests,
                          ListingImageStorage imageStorage) {
        this.listings = listings;
        this.users = users;
        this.moderationHistory = moderationHistory;
        this.followedListings = followedListings;
        this.requests = requests;
        this.imageStorage = imageStorage;
    }

    @Transactional(readOnly = true)
    public Page<ListingResponse> search(String keyword,
                                        ListingCategory category,
                                        ItemCondition condition,
                                        TransactionType transactionType,
                                        ListingStatus status,
                                        Pageable pageable) {
        String query = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return listings.search(query, category, condition, transactionType, status,
                ListingStatus.COMPLETED, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Map<ListingCategory, Long> categoryCounts() {
        Map<ListingCategory, Long> counts = new EnumMap<>(ListingCategory.class);
        for (ListingCategory category : ListingCategory.values()) {
            counts.put(category, 0L);
        }
        for (CategoryCountResponse row : listings.countVisibleByCategory()) {
            counts.put(row.category(), row.count());
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public ListingResponse get(Long id) {
        return toResponse(findActiveListing(id));
    }

    @Transactional
    public ListingResponse create(String email, ListingUpsertRequest request) {
        return create(email, request, null);
    }

    @Transactional
    public ListingResponse create(String email, ListingUpsertRequest request, MultipartFile image) {
        AppUser owner = findUser(email);
        requireNotAdmin(owner, "Admins cannot create listings");
        validatePrice(request);
        boolean uploadedImage = image != null && !image.isEmpty();
        rejectClientImageUrl(request.imageUrl());
        String imageUrl = uploadedImage ? imageStorage.store(image) : null;
        if (uploadedImage) {
            imageStorage.cleanupUploadOnRollback(imageUrl);
        }
        Listing listing = new Listing(request.title().trim(), request.description().trim(), request.category(),
                request.condition(), request.transactionType(), request.price(), imageUrl,
                owner);
        return toResponse(listings.save(listing));
    }

    @Transactional
    public ListingResponse update(String email, Long id, ListingUpsertRequest request) {
        return update(email, id, request, null);
    }

    @Transactional
    public ListingResponse update(String email, Long id, ListingUpsertRequest request, MultipartFile image) {
        AppUser owner = findUser(email);
        requireNotAdmin(owner, "Admins cannot edit marketplace listings");
        Listing listing = findActiveListing(id);
        requireOwner(listing, owner);
        if (listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Only available listings can be edited");
        }
        validatePrice(request);
        String previousImageUrl = listing.getImageUrl();
        boolean uploadedImage = image != null && !image.isEmpty();
        String imageUrl;
        if (uploadedImage) {
            if (!java.util.Objects.equals(request.imageUrl(), previousImageUrl)) {
                rejectExternalImageUrl(request.imageUrl());
            }
            imageUrl = imageStorage.store(image);
        } else {
            imageUrl = requestedExistingImage(request.imageUrl(), previousImageUrl);
        }
        if (uploadedImage) {
            imageStorage.cleanupUploadOnRollback(imageUrl);
        }
        if (!java.util.Objects.equals(previousImageUrl, imageUrl)
                && !listings.existsByImageUrlAndIdNot(previousImageUrl, id)) {
            imageStorage.cleanupAfterCompletion(previousImageUrl);
        }
        listing.updateDetails(request.title().trim(), request.description().trim(), request.category(),
                request.condition(), request.transactionType(), request.price(),
                imageUrl);
        return toResponse(listing);
    }

    @Transactional
    public void delete(String email, Long id) {
        AppUser owner = findUser(email);
        requireNotAdmin(owner, "Admins cannot delete listings through owner actions");
        Listing listing = findActiveListing(id);
        requireOwner(listing, owner);
        if (listing.getStatus() == ListingStatus.COMPLETED) {
            throw new BusinessException(HttpStatus.CONFLICT, "Completed listings are archived and read-only");
        }
        if (listing.getStatus() == ListingStatus.RESERVED) {
            throw new BusinessException(HttpStatus.CONFLICT, "Cancel the accepted request before deleting this listing");
        }
        requests.findByListingIdAndStatus(id, com.hrodland.campusloop.model.ExchangeRequestStatus.PENDING)
                .forEach(request -> request.setStatus(com.hrodland.campusloop.model.ExchangeRequestStatus.DECLINED));
        followedListings.deleteByListingId(id);
        listing.archive();
    }

    @Transactional(readOnly = true)
    public Page<ListingResponse> getAllForModeration(Pageable pageable) {
        return listings.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ListingResponse getForModeration(Long id) {
        return toResponse(findListing(id));
    }

    @Transactional
    public void moderateDelete(String adminEmail, Long id, String reason) {
        AppUser admin = findUser(adminEmail);
        if (admin.getRole() != UserRole.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Only admins can moderate listings");
        }
        Listing listing = listings.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
        if (listing.getDeletedAt() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "This listing is already archived");
        }
        if (listing.getStatus() == ListingStatus.COMPLETED) {
            throw new BusinessException(HttpStatus.CONFLICT, "Completed listings are archived and read-only");
        }
        String normalizedReason = reason == null ? null : reason.trim();
        if (normalizedReason == null || normalizedReason.isBlank() || normalizedReason.length() > 1000) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "A moderation reason of 1 to 1000 characters is required");
        }
        for (var request : requests.findByListingId(id)) {
            if (request.getStatus() == com.hrodland.campusloop.model.ExchangeRequestStatus.PENDING
                    || request.getStatus() == com.hrodland.campusloop.model.ExchangeRequestStatus.ACCEPTED) {
                request.setStatus(com.hrodland.campusloop.model.ExchangeRequestStatus.CANCELLED);
                request.resetClosureConfirmations();
            }
        }
        followedListings.deleteByListingId(id);
        listing.archive();
        moderationHistory.save(new ListingModerationHistory(listing.getId(), admin.getId(), normalizedReason, "ARCHIVE"));
    }

    @Transactional(readOnly = true)
    public List<ModerationHistoryResponse> getModerationHistory(Long listingId) {
        return moderationHistory.findByListingIdOrderByCreatedAtDesc(listingId).stream()
                .map(entry -> new ModerationHistoryResponse(entry.getId(), entry.getListingId(), entry.getAdminId(),
                        entry.getReason(), entry.getAction(), entry.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ListingResponse> getOwnedListings(String email) {
        AppUser owner = findUser(email);
        return listings.findByOwnerIdAndDeletedAtIsNullAndStatusNotOrderByCreatedAtDesc(
                        owner.getId(), ListingStatus.COMPLETED).stream()
                .map(this::toResponse).toList();
    }

    private void validatePrice(ListingUpsertRequest request) {
        if (request.transactionType() == TransactionType.SALE
                && (request.price() == null || request.price().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Sale listings require a price greater than zero");
        }
        if (request.transactionType() != TransactionType.SALE && request.price() != null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Only sale listings can have a price");
        }
    }

    private void rejectClientImageUrl(String imageUrl) {
        if (imageUrl != null && !imageUrl.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Upload listing images using the image file field");
        }
    }

    private void rejectExternalImageUrl(String imageUrl) {
        if (imageUrl != null && (imageUrl.trim().regionMatches(true, 0, "http://", 0, 7)
                || imageUrl.trim().regionMatches(true, 0, "https://", 0, 8))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "External listing images are not supported");
        }
    }

    private String requestedExistingImage(String requestedImage, String currentImage) {
        if (requestedImage == null || requestedImage.isBlank()) {
            return null;
        }
        String normalized = requestedImage.trim();
        if (!normalized.equals(currentImage)) {
            rejectExternalImageUrl(normalized);
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Choose an image using the upload field");
        }
        return currentImage;
    }

    private Listing findListing(Long id) {
        return listings.findById(id).orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
    }

    private Listing findActiveListing(Long id) {
        Listing listing = findListing(id);
        if (listing.getDeletedAt() != null || listing.getOwner().isBanned()) {
            throw new ResourceNotFoundException("Listing not found");
        }
        return listing;
    }

    private AppUser findUser(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void requireOwner(Listing listing, AppUser user) {
        if (!listing.getOwner().getId().equals(user.getId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "You do not own this listing");
        }
    }

    private void requireNotAdmin(AppUser user, String message) {
        if (user.getRole() == UserRole.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, message);
        }
    }

    public ListingResponse toResponse(Listing listing) {
        return new ListingResponse(listing.getId(), listing.getTitle(), listing.getDescription(),
                listing.getCategory(), listing.getCondition(), listing.getTransactionType(), listing.getPrice(),
                listing.getImageUrl(), listing.getStatus(), listing.getOwner().getId(),
                listing.getOwner().getFullName(), listing.getCreatedAt(), listing.getDeletedAt());
    }
}
