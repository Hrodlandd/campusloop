package com.hrodland.campusloop.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "listings")
public class Listing {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 5000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ListingCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ItemCondition condition;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TransactionType transactionType;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    @Column(length = 2048)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ListingStatus status = ListingStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private AppUser owner;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant deletedAt;

    @Version
    private long version;

    protected Listing() {
    }

    public Listing(String title, String description, ListingCategory category, ItemCondition condition,
                   TransactionType transactionType, BigDecimal price, String imageUrl, AppUser owner) {
        updateDetails(title, description, category, condition, transactionType, price, imageUrl);
        this.owner = owner;
    }

    public void updateDetails(String title, String description, ListingCategory category, ItemCondition condition,
                              TransactionType transactionType, BigDecimal price, String imageUrl) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.condition = condition;
        this.transactionType = transactionType;
        this.price = price;
        this.imageUrl = imageUrl;
    }

    public void setStatus(ListingStatus status) {
        this.status = status;
    }

    public void archive() {
        if (deletedAt == null) {
            deletedAt = Instant.now();
        }
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public ListingCategory getCategory() {
        return category;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public AppUser getOwner() {
        return owner;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }
}
