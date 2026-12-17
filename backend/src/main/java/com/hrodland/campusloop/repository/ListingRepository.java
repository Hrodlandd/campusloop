package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.Listing;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import com.hrodland.campusloop.dto.CategoryCountResponse;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long> {
    boolean existsByImageUrlAndIdNot(String imageUrl, Long id);

    @Query("""
            select new com.hrodland.campusloop.dto.CategoryCountResponse(l.category, count(l))
            from Listing l
            where l.status = com.hrodland.campusloop.model.ListingStatus.AVAILABLE
              and l.deletedAt is null
              and l.owner.banned = false
            group by l.category
            """)
    List<CategoryCountResponse> countVisibleByCategory();

    @Query("""
            select l from Listing l
            where (:keyword is null
                or lower(cast(l.title as string)) like lower(concat('%', cast(:keyword as string), '%'))
                or lower(cast(l.description as string)) like lower(concat('%', cast(:keyword as string), '%')))
              and (:category is null or l.category = :category)
              and (:condition is null or l.condition = :condition)
              and (:transactionType is null or l.transactionType = :transactionType)
              and (:status is null or l.status = :status)
              and l.status <> :archivedStatus
              and l.deletedAt is null
              and l.owner.banned = false
            """)
    @EntityGraph(attributePaths = "owner")
    Page<Listing> search(@Param("keyword") String keyword,
                         @Param("category") ListingCategory category,
                         @Param("condition") ItemCondition condition,
                         @Param("transactionType") TransactionType transactionType,
                         @Param("status") ListingStatus status,
                         @Param("archivedStatus") ListingStatus archivedStatus,
                         Pageable pageable);

    @EntityGraph(attributePaths = "owner")
    List<Listing> findByOwnerIdAndDeletedAtIsNullAndStatusNotOrderByCreatedAtDesc(
            Long ownerId, ListingStatus status);

    @EntityGraph(attributePaths = "owner")
    Page<Listing> findAll(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Listing l join fetch l.owner where l.id = :id")
    Optional<Listing> findByIdForUpdate(@Param("id") Long id);
}
