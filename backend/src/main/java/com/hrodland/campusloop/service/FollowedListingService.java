package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.FollowedListing;
import com.hrodland.campusloop.model.Listing;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.FollowedListingRepository;
import com.hrodland.campusloop.repository.ListingRepository;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FollowedListingService {
    private final FollowedListingRepository followedListings;
    private final ListingRepository listings;
    private final UserRepository users;
    private final ListingService listingService;

    public FollowedListingService(FollowedListingRepository followedListings, ListingRepository listings,
                                  UserRepository users, ListingService listingService) {
        this.followedListings = followedListings;
        this.listings = listings;
        this.users = users;
        this.listingService = listingService;
    }

    @Transactional(readOnly = true)
    public List<ListingResponse> getFollowed(String email) {
        AppUser user = requireMarketplaceUser(email);
        return followedListings.findVisibleListingsByUserId(user.getId(), ListingStatus.COMPLETED)
                .stream().map(listingService::toResponse).toList();
    }

    @Transactional
    public ListingResponse follow(String email, Long listingId) {
        AppUser user = requireMarketplaceUser(email);
        Listing listing = listings.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
        if (listing.getDeletedAt() != null || listing.getStatus() == ListingStatus.COMPLETED
                || listing.getOwner().isBanned()) {
            throw new ResourceNotFoundException("Listing not found");
        }
        if (!followedListings.existsByUserIdAndListingId(user.getId(), listingId)) {
            followedListings.save(new FollowedListing(user, listing));
        }
        return listingService.toResponse(listing);
    }

    @Transactional
    public void unfollow(String email, Long listingId) {
        AppUser user = requireMarketplaceUser(email);
        followedListings.deleteByUserIdAndListingId(user.getId(), listingId);
    }

    private AppUser requireMarketplaceUser(String email) {
        AppUser user = users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getRole() == UserRole.ADMIN || user.isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Only active marketplace users can follow listings");
        }
        return user;
    }
}
