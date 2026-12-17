package com.hrodland.campusloop.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.hrodland.campusloop.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;

@Component
public class AuthRateLimiter {
    private final int registrationLimitPerHour;
    private final Cache<String, Window> windows = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofHours(1))
            .maximumSize(100_000)
            .build();

    public AuthRateLimiter(@Value("${app.security.registration-limit-per-hour:20}") int registrationLimitPerHour) {
        if (registrationLimitPerHour < 1) {
            throw new IllegalArgumentException("Registration limit per hour must be at least 1");
        }
        this.registrationLimitPerHour = registrationLimitPerHour;
    }

    public void checkLogin(String remoteAddress, String email) {
        check("login:" + remoteAddress + ":" + email.trim().toLowerCase(Locale.ROOT), 5, Duration.ofMinutes(1));
    }

    public void checkRegistration(String remoteAddress) {
        check("register:" + remoteAddress, registrationLimitPerHour, Duration.ofHours(1));
    }

    private void check(String key, int limit, Duration period) {
        Window window = windows.get(key, ignored -> new Window());
        if (!window.record(limit, period.toNanos(), System.nanoTime())) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Too many authentication attempts");
        }
    }

    private static final class Window {
        private long startedAt;
        private int attempts;

        private synchronized boolean record(int limit, long periodNanos, long now) {
            if (attempts == 0 || now - startedAt >= periodNanos) {
                startedAt = now;
                attempts = 0;
            }
            return ++attempts <= limit;
        }
    }
}
