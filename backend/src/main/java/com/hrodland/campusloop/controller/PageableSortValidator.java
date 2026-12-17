package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.exception.BusinessException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.util.Set;

final class PageableSortValidator {
    private static final Set<String> ALLOWED_PROPERTIES = Set.of("createdAt", "price", "title");

    private PageableSortValidator() {
    }

    static void validate(Pageable pageable) {
        boolean invalid = pageable.getSort().stream()
                .anyMatch(order -> !ALLOWED_PROPERTIES.contains(order.getProperty()));
        if (invalid) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Unsupported sort field");
        }
    }
}
