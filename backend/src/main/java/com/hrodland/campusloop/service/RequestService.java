package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.ExchangeRequestResponse;
import com.hrodland.campusloop.dto.RequestCreateRequest;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.ExchangeRequest;
import com.hrodland.campusloop.model.ExchangeRequestStatus;
import com.hrodland.campusloop.model.Listing;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.ExchangeRequestRepository;
import com.hrodland.campusloop.repository.FollowedListingRepository;
import com.hrodland.campusloop.repository.ListingRepository;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RequestService {
    private final ExchangeRequestRepository requests;
    private final FollowedListingRepository followedListings;
    private final ListingRepository listings;
    private final UserRepository users;

    public RequestService(ExchangeRequestRepository requests, FollowedListingRepository followedListings,
                          ListingRepository listings, UserRepository users) {
        this.requests = requests;
        this.followedListings = followedListings;
        this.listings = listings;
        this.users = users;
    }

    @Transactional
    public ExchangeRequestResponse create(String email, Long listingId, RequestCreateRequest request) {
        AppUser requester = findUser(email);
        requireNotAdmin(requester, "Admins cannot create exchange requests");
        Listing listing = listings.findByIdForUpdate(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
        if (listing.getDeletedAt() != null || listing.getOwner().isBanned()) {
            throw new ResourceNotFoundException("Listing not found");
        }
        if (listing.getOwner().getId().equals(requester.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "You cannot request your own listing");
        }
        if (listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new BusinessException(HttpStatus.CONFLICT, "This listing is not available");
        }
        if (requests.existsByListingIdAndRequesterIdAndStatus(
                listingId, requester.getId(), ExchangeRequestStatus.PENDING)) {
            throw new BusinessException(HttpStatus.CONFLICT, "You already have a pending request for this listing");
        }
        String message = request.message() == null || request.message().isBlank() ? null : request.message().trim();
        return toResponse(requests.save(new ExchangeRequest(listing, requester, message)));
    }

    @Transactional
    public ExchangeRequestResponse accept(String email, Long requestId) {
        AppUser owner = findUser(email);
        requireNotAdmin(owner, "Admins cannot accept exchange requests");
        Listing listing = lockRequestListing(requestId);
        ExchangeRequest request = lockRequest(requestId);
        if (!listing.getOwner().getId().equals(owner.getId())) {
            throw new ResourceNotFoundException("Request not found");
        }
        if (owner.isBanned() || request.getRequester().isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Banned participants cannot process requests");
        }
        if (request.getStatus() != ExchangeRequestStatus.PENDING
                || listing.getDeletedAt() != null
                || listing.getOwner().isBanned()
                || listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new BusinessException(HttpStatus.CONFLICT, "This request can no longer be accepted");
        }
        request.setStatus(ExchangeRequestStatus.ACCEPTED);
        listing.setStatus(ListingStatus.RESERVED);
        requests.findByListingIdAndStatus(listing.getId(), ExchangeRequestStatus.PENDING).stream()
                .filter(other -> !other.getId().equals(request.getId()))
                .forEach(other -> other.setStatus(ExchangeRequestStatus.DECLINED));
        return toResponse(request);
    }

    @Transactional
    public ExchangeRequestResponse decline(String email, Long requestId) {
        AppUser owner = findUser(email);
        requireNotAdmin(owner, "Admins cannot decline exchange requests");
        Listing listing = lockRequestListing(requestId);
        ExchangeRequest request = lockRequest(requestId);
        if (!listing.getOwner().getId().equals(owner.getId())) {
            throw new ResourceNotFoundException("Request not found");
        }
        if (owner.isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Banned participants cannot process requests");
        }
        if (request.getStatus() != ExchangeRequestStatus.PENDING || listing.getDeletedAt() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "Only active pending requests can be declined");
        }
        request.setStatus(ExchangeRequestStatus.DECLINED);
        return toResponse(request);
    }

    @Transactional
    public ExchangeRequestResponse confirmClosure(String email, Long requestId) {
        AppUser user = findUser(email);
        requireNotAdmin(user, "Admins cannot confirm exchange closures");
        Listing listing = lockRequestListing(requestId);
        ExchangeRequest request = lockRequest(requestId);
        ensureActiveParticipants(listing, request);
        if (request.getStatus() != ExchangeRequestStatus.ACCEPTED) {
            throw new BusinessException(HttpStatus.CONFLICT, "Only accepted requests can be closed");
        }
        Long ownerId = listing.getOwner().getId();
        Long requesterId = request.getRequester().getId();
        if (user.getId().equals(ownerId)) {
            request.confirmOwnerClosure();
        } else if (user.getId().equals(requesterId)) {
            request.confirmRequesterClosure();
        } else {
            throw new BusinessException(HttpStatus.FORBIDDEN, "You are not a participant in this request");
        }
        if (request.isOwnerConfirmedClosure() && request.isRequesterConfirmedClosure()) {
            request.setStatus(ExchangeRequestStatus.COMPLETED);
            listing.setStatus(ListingStatus.COMPLETED);
            followedListings.deleteByListingId(listing.getId());
        }
        return toResponse(request);
    }

    @Transactional
    public ExchangeRequestResponse cancel(String email, Long requestId) {
        AppUser user = findUser(email);
        requireNotAdmin(user, "Admins cannot cancel exchange requests");
        Listing listing = lockRequestListing(requestId);
        ExchangeRequest request = lockRequest(requestId);
        if (listing.getDeletedAt() != null) {
            throw new ResourceNotFoundException("Listing not found");
        }
        boolean isOwner = listing.getOwner().getId().equals(user.getId());
        boolean isRequester = request.getRequester().getId().equals(user.getId());
        if (!isOwner && !isRequester) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "You are not a participant in this request");
        }
        if (request.getStatus() == ExchangeRequestStatus.PENDING && isRequester) {
            ensureActiveParticipants(listing, request);
            request.setStatus(ExchangeRequestStatus.CANCELLED);
            return toResponse(request);
        }
        if (request.getStatus() != ExchangeRequestStatus.ACCEPTED) {
            throw new BusinessException(HttpStatus.CONFLICT, "This request can no longer be cancelled");
        }
        if (user.isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Banned participants cannot cancel requests");
        }
        request.setStatus(ExchangeRequestStatus.CANCELLED);
        request.resetClosureConfirmations();
        listing.setStatus(ListingStatus.AVAILABLE);
        return toResponse(request);
    }

    private Listing lockRequestListing(Long requestId) {
        Long listingId = requests.findListingIdById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        return listings.findByIdForUpdate(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
    }

    private ExchangeRequest lockRequest(Long requestId) {
        return requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
    }

    private void ensureActiveParticipants(Listing listing, ExchangeRequest request) {
        if (listing.getDeletedAt() != null) {
            throw new ResourceNotFoundException("Listing not found");
        }
        if (listing.getOwner().isBanned() || request.getRequester().isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Banned participants cannot use this request");
        }
    }

    @Transactional(readOnly = true)
    public List<ExchangeRequestResponse> getSent(String email) {
        AppUser requester = findUser(email);
        return requests.findByRequesterIdAndStatusNotOrderByCreatedAtDesc(
                        requester.getId(), ExchangeRequestStatus.CANCELLED).stream()
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ExchangeRequestResponse> getReceived(String email) {
        AppUser owner = findUser(email);
        return requests.findByListingOwnerIdAndStatusNotOrderByCreatedAtDesc(
                        owner.getId(), ExchangeRequestStatus.CANCELLED).stream()
                .map(this::toResponse).toList();
    }

    private AppUser findUser(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void requireNotAdmin(AppUser user, String message) {
        if (user.getRole() == UserRole.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, message);
        }
    }

    private ExchangeRequestResponse toResponse(ExchangeRequest request) {
        return new ExchangeRequestResponse(request.getId(), request.getListing().getId(),
                request.getListing().getTitle(), request.getRequester().getId(),
                request.getRequester().getFullName(), request.getMessage(), request.getStatus(),
                request.isOwnerConfirmedClosure(), request.isRequesterConfirmedClosure(),
                request.getCreatedAt(), request.getUpdatedAt());
    }
}
