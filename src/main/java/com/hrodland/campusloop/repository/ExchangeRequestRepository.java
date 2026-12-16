package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.ExchangeRequest;
import com.hrodland.campusloop.model.ExchangeRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, Long> {
    boolean existsByListingIdAndRequesterIdAndStatus(Long listingId, Long requesterId, ExchangeRequestStatus status);

    List<ExchangeRequest> findByRequesterIdOrderByCreatedAtDesc(Long requesterId);

    List<ExchangeRequest> findByListingOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<ExchangeRequest> findByListingIdAndStatus(Long listingId, ExchangeRequestStatus status);

    Optional<ExchangeRequest> findByIdAndListingOwnerId(Long id, Long ownerId);

    void deleteByListingId(Long listingId);
}
