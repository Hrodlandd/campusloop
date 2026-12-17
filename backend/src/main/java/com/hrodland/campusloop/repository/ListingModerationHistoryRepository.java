package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.ListingModerationHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ListingModerationHistoryRepository extends JpaRepository<ListingModerationHistory, Long> {
    List<ListingModerationHistory> findByListingIdOrderByCreatedAtDesc(Long listingId);
}
