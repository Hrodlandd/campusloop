package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.ExchangeRequest;
import com.hrodland.campusloop.model.ExchangeRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, Long> {
    @Query("select r.listing.id from ExchangeRequest r where r.id = :requestId")
    Optional<Long> findListingIdById(@Param("requestId") Long requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ExchangeRequest r where r.id = :requestId")
    Optional<ExchangeRequest> findByIdForUpdate(@Param("requestId") Long requestId);

    boolean existsByListingIdAndRequesterIdAndStatus(Long listingId, Long requesterId, ExchangeRequestStatus status);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "requester"})
    List<ExchangeRequest> findByRequesterIdAndStatusNotOrderByCreatedAtDesc(
            Long requesterId, ExchangeRequestStatus status);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "requester"})
    List<ExchangeRequest> findByListingOwnerIdAndStatusNotOrderByCreatedAtDesc(
            Long ownerId, ExchangeRequestStatus status);

    List<ExchangeRequest> findByListingIdAndStatus(Long listingId, ExchangeRequestStatus status);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "requester"})
    List<ExchangeRequest> findByListingId(Long listingId);
}
