package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.FollowedListing;
import com.hrodland.campusloop.model.Listing;
import com.hrodland.campusloop.model.ListingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FollowedListingRepository extends JpaRepository<FollowedListing, Long> {
    boolean existsByUserIdAndListingId(Long userId, Long listingId);

    void deleteByUserIdAndListingId(Long userId, Long listingId);

    void deleteByListingId(Long listingId);

    @Query("""
            select listing from FollowedListing followed
            join followed.listing listing
            join fetch listing.owner
            where followed.user.id = :userId
              and listing.deletedAt is null
              and listing.status <> :completedStatus
              and listing.owner.banned = false
            order by followed.createdAt desc
            """)
    List<Listing> findVisibleListingsByUserId(@Param("userId") Long userId,
                                              @Param("completedStatus") ListingStatus completedStatus);
}
