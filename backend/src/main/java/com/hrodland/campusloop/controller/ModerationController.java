package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.dto.ModerationDeleteRequest;
import com.hrodland.campusloop.dto.ModerationHistoryResponse;
import com.hrodland.campusloop.service.ListingService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@RequestMapping("/api/admin/listings")
public class ModerationController {
    private final ListingService listingService;

    public ModerationController(ListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping
    public Page<ListingResponse> listings(@PageableDefault(size = 24, sort = "createdAt",
            direction = Sort.Direction.DESC) Pageable pageable) {
        PageableSortValidator.validate(pageable);
        return listingService.getAllForModeration(pageable);
    }

    @GetMapping("/{id}")
    public ListingResponse get(@PathVariable Long id) {
        return listingService.getForModeration(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication authentication, @PathVariable Long id,
                       @Valid @RequestBody ModerationDeleteRequest request) {
        listingService.moderateDelete(authentication.getName(), id, request.reason());
    }

    @GetMapping("/{id}/history")
    public java.util.List<ModerationHistoryResponse> history(@PathVariable Long id) {
        return listingService.getModerationHistory(id);
    }
}
