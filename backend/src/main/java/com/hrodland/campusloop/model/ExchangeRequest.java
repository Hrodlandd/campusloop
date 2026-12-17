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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "exchange_requests")
public class ExchangeRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id", nullable = false)
    private Listing listing;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private AppUser requester;

    @Column(length = 2000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ExchangeRequestStatus status = ExchangeRequestStatus.PENDING;

    @Column(nullable = false)
    private boolean ownerConfirmedClosure;

    @Column(nullable = false)
    private boolean requesterConfirmedClosure;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ExchangeRequest() {
    }

    public ExchangeRequest(Listing listing, AppUser requester, String message) {
        this.listing = listing;
        this.requester = requester;
        this.message = message;
    }

    public void setStatus(ExchangeRequestStatus status) {
        this.status = status;
    }

    public void confirmOwnerClosure() {
        this.ownerConfirmedClosure = true;
    }

    public void confirmRequesterClosure() {
        this.requesterConfirmedClosure = true;
    }

    public void resetClosureConfirmations() {
        this.ownerConfirmedClosure = false;
        this.requesterConfirmedClosure = false;
    }

    public boolean isOwnerConfirmedClosure() {
        return ownerConfirmedClosure;
    }

    public boolean isRequesterConfirmedClosure() {
        return requesterConfirmedClosure;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Listing getListing() {
        return listing;
    }

    public AppUser getRequester() {
        return requester;
    }

    public String getMessage() {
        return message;
    }

    public ExchangeRequestStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
