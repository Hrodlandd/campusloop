package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.dto.ListingUpsertRequest;
import com.hrodland.campusloop.model.ChatMessage;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.Listing;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import com.hrodland.campusloop.repository.ExchangeRequestRepository;
import com.hrodland.campusloop.repository.ChatMessageRepository;
import com.hrodland.campusloop.repository.ListingRepository;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

@Service
public class ListingService {
    private final ListingRepository listings;
    private final UserRepository users;
    private final ExchangeRequestRepository requests;
    private final ChatMessageRepository messages;
    private final ListingImageStorage imageStorage;

    public ListingService(ListingRepository listings, UserRepository users, ExchangeRequestRepository requests,
                          ChatMessageRepository messages, ListingImageStorage imageStorage) {
        this.listings = listings;
        this.users = users;
        this.requests = requests;
        this.messages = messages;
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
        return listings.search(query, category, condition, transactionType, status, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ListingResponse get(Long id) {
        return toResponse(findListing(id));
    }

    @Transactional
    public ListingResponse create(String email, ListingUpsertRequest request) {
        return create(email, request, null);
    }

    @Transactional
    public ListingResponse create(String email, ListingUpsertRequest request, MultipartFile image) {
        AppUser owner = findUser(email);
        validatePrice(request);
        boolean uploadedImage = image != null && !image.isEmpty();
        String imageUrl = !uploadedImage
                ? normalizeImageUrl(request.imageUrl())
                : imageStorage.store(image);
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
        Listing listing = findListing(id);
        requireOwner(listing, owner);
        if (listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Only available listings can be edited");
        }
        validatePrice(request);
        String previousImageUrl = listing.getImageUrl();
        boolean uploadedImage = image != null && !image.isEmpty();
        String imageUrl = !uploadedImage
                ? normalizeImageUrl(request.imageUrl())
                : imageStorage.store(image);
        if (uploadedImage) {
            imageStorage.cleanupUploadOnRollback(imageUrl);
        }
        if (!java.util.Objects.equals(previousImageUrl, imageUrl)) {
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
        Listing listing = findListing(id);
        requireOwner(listing, owner);
        removeListing(listing);
    }

    @Transactional(readOnly = true)
    public Page<ListingResponse> getAllForModeration(Pageable pageable) {
        return listings.findAll(pageable).map(this::toResponse);
    }

    @Transactional
    public void moderateDelete(Long id) {
        removeListing(findListing(id));
    }

    @Transactional(readOnly = true)
    public java.util.List<ListingResponse> getOwnedListings(String email) {
        AppUser owner = findUser(email);
        return listings.findByOwnerIdOrderByCreatedAtDesc(owner.getId()).stream().map(this::toResponse).toList();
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

    private String normalizeImageUrl(String imageUrl) {
        return imageUrl == null || imageUrl.isBlank() ? null : imageUrl.trim();
    }

    private Listing findListing(Long id) {
        return listings.findById(id).orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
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

    private void removeListing(Listing listing) {
        String imageUrl = listing.getImageUrl();
        messages.deleteByRequestListingId(listing.getId());
        requests.deleteByListingId(listing.getId());
        listings.delete(listing);
        imageStorage.cleanupAfterCompletion(imageUrl);
    }

    private ListingResponse toResponse(Listing listing) {
        return new ListingResponse(listing.getId(), listing.getTitle(), listing.getDescription(),
                listing.getCategory(), listing.getCondition(), listing.getTransactionType(), listing.getPrice(),
                listing.getImageUrl(), listing.getStatus(), listing.getOwner().getId(),
                listing.getOwner().getFullName(), listing.getCreatedAt());
    }
}
