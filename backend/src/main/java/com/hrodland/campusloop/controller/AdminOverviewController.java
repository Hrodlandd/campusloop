package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.model.ListingStatus;
import com.hrodland.campusloop.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/overview")
public class AdminOverviewController {
    private final UserRepository users;
    private final EntityManager entityManager;

    public AdminOverviewController(UserRepository users, EntityManager entityManager) {
        this.users = users;
        this.entityManager = entityManager;
    }

    @GetMapping
    public Overview overview() {
        Long publishedListings = entityManager.createQuery(
                        "select count(l) from Listing l where l.deletedAt is null and l.status = :status",
                        Long.class)
                .setParameter("status", ListingStatus.AVAILABLE)
                .getSingleResult();
        return new Overview(users.count(), publishedListings);
    }

    public record Overview(long registeredUsers, long publishedListings) {
    }
}
