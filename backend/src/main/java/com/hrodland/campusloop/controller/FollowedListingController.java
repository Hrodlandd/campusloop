package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.service.FollowedListingService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users/me/followed")
public class FollowedListingController {
    private final FollowedListingService followedListingService;

    public FollowedListingController(FollowedListingService followedListingService) {
        this.followedListingService = followedListingService;
    }

    @GetMapping
    public List<ListingResponse> getFollowed(Authentication authentication) {
        return followedListingService.getFollowed(authentication.getName());
    }

    @PostMapping("/{listingId}")
    public ListingResponse follow(Authentication authentication, @PathVariable Long listingId) {
        return followedListingService.follow(authentication.getName(), listingId);
    }

    @DeleteMapping("/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfollow(Authentication authentication, @PathVariable Long listingId) {
        followedListingService.unfollow(authentication.getName(), listingId);
    }
}
