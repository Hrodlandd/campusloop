package com.hrodland.campusloop.repository;

import com.hrodland.campusloop.model.ItemCondition;
import com.hrodland.campusloop.model.Listing;
import com.hrodland.campusloop.model.ListingCategory;
import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.model.TransactionType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long> {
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
    Page<Listing> search(@Param("keyword") String keyword,
                         @Param("category") ListingCategory category,
                         @Param("condition") ItemCondition condition,
                         @Param("transactionType") TransactionType transactionType,
                         @Param("status") ListingStatus status,
                         @Param("archivedStatus") ListingStatus archivedStatus,
                         Pageable pageable);

    List<Listing> findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Listing l join fetch l.owner where l.id = :id")
    Optional<Listing> findByIdForUpdate(@Param("id") Long id);
}
