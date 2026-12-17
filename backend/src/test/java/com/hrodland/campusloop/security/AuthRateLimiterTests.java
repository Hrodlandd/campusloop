package com.hrodland.campusloop.security;

import com.hrodland.campusloop.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthRateLimiterTests {
    @Test
    void appliesLoginLimitPerIpAndNormalizedEmail() {
        AuthRateLimiter limiter = new AuthRateLimiter(3);
        for (int attempt = 0; attempt < 5; attempt++) {
            limiter.checkLogin("192.0.2.1", "USER@IITU.EDU.KZ");
        }

        assertThatThrownBy(() -> limiter.checkLogin("192.0.2.1", "user@iitu.edu.kz"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Too many");
        limiter.checkLogin("192.0.2.2", "user@iitu.edu.kz");
        limiter.checkLogin("192.0.2.1", "other@iitu.edu.kz");
    }

    @Test
    void appliesRegistrationLimitPerIp() {
        AuthRateLimiter limiter = new AuthRateLimiter(3);
        limiter.checkRegistration("192.0.2.1");
        limiter.checkRegistration("192.0.2.1");
        limiter.checkRegistration("192.0.2.1");

        assertThatThrownBy(() -> limiter.checkRegistration("192.0.2.1"))
                .isInstanceOf(BusinessException.class);
        limiter.checkRegistration("192.0.2.2");
    }

    @Test
    void usesConfiguredRegistrationLimit() {
        AuthRateLimiter limiter = new AuthRateLimiter(5);

        for (int attempt = 0; attempt < 5; attempt++) {
            limiter.checkRegistration("192.0.2.1");
        }

        assertThatThrownBy(() -> limiter.checkRegistration("192.0.2.1"))
                .isInstanceOf(BusinessException.class);
    }
}
