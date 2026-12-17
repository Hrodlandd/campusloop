package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.dto.ListingResponse;
import com.hrodland.campusloop.dto.ListingUpsertRequest;
import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import com.hrodland.campusloop.service.ListingService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import com.hrodland.campusloop.model.ListingCategory;

@RestController
@RequestMapping("/api/listings")
public class ListingController {
    private final ListingService listingService;

    public ListingController(ListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping
    public Page<ListingResponse> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ListingCategory category,
            @RequestParam(required = false) ItemCondition condition,
            @RequestParam(required = false) TransactionType transactionType,
            @RequestParam(required = false) ListingStatus status,
            @PageableDefault(size = 12, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PageableSortValidator.validate(pageable);
        return listingService.search(keyword, category, condition, transactionType, status, pageable);
    }

    @GetMapping("/category-counts")
    public Map<ListingCategory, Long> categoryCounts() {
        return listingService.categoryCounts();
    }

    @GetMapping("/{id}")
    public ListingResponse get(@PathVariable Long id) {
        return listingService.get(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ListingResponse create(Authentication authentication, @Valid @RequestBody ListingUpsertRequest request) {
        return listingService.create(authentication.getName(), request);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ListingResponse createWithImage(Authentication authentication,
                                           @Valid @RequestPart("listing") ListingUpsertRequest request,
                                           @RequestPart(value = "image", required = false) MultipartFile image) {
        return listingService.create(authentication.getName(), request, image);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ListingResponse update(Authentication authentication, @PathVariable Long id,
                                  @Valid @RequestBody ListingUpsertRequest request) {
        return listingService.update(authentication.getName(), id, request);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ListingResponse updateWithImage(Authentication authentication, @PathVariable Long id,
                                           @Valid @RequestPart("listing") ListingUpsertRequest request,
                                           @RequestPart(value = "image", required = false) MultipartFile image) {
        return listingService.update(authentication.getName(), id, request, image);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication authentication, @PathVariable Long id) {
        listingService.delete(authentication.getName(), id);
    }

    @GetMapping("/mine")
    public List<ListingResponse> mine(Authentication authentication) {
        return listingService.getOwnedListings(authentication.getName());
    }
}
