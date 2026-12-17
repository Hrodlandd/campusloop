package com.hrodland.campusloop.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "listing_moderation_history")
public class ListingModerationHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column
    private Long listingId;

    @Column(nullable = false)
    private Long adminId;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(nullable = false, length = 32)
    private String action;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ListingModerationHistory() {
    }

    public ListingModerationHistory(Long listingId, Long adminId, String reason, String action) {
        this.listingId = listingId;
        this.adminId = adminId;
        this.reason = reason;
        this.action = action;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getListingId() {
        return listingId;
    }

    public Long getAdminId() {
        return adminId;
    }

    public String getReason() {
        return reason;
    }

    public String getAction() {
        return action;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
