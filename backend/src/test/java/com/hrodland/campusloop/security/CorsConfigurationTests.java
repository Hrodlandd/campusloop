package com.hrodland.campusloop.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class CorsConfigurationTests {
    @Autowired
    private CorsConfigurationSource corsConfigurationSource;

    @Test
    void allowsStandardLocalFrontendOriginsByDefault() {
        var configuration = corsConfigurationSource.getCorsConfiguration(
                new MockHttpServletRequest("GET", "/api/auth/login"));

        assertThat(configuration.getAllowedOrigins()).contains(
                "http://localhost:5173", "http://127.0.0.1:5173");
        assertThat(configuration.checkOrigin("http://localhost:5173"))
                .isEqualTo("http://localhost:5173");
        assertThat(configuration.checkOrigin("http://127.0.0.1:5173"))
                .isEqualTo("http://127.0.0.1:5173");
    }

    @Test
    void allowsOnlyExplicitConfiguredOrigins() {
        var source = new SecurityConfig().corsConfigurationSource(
                "https://campus.example.edu, https://admin.example.edu", new MockEnvironment());
        var configuration = source.getCorsConfiguration(new MockHttpServletRequest("GET", "/api/listings"));

        assertThat(configuration.checkOrigin("https://campus.example.edu"))
                .isEqualTo("https://campus.example.edu");
        assertThat(configuration.checkOrigin("https://attacker.example")).isNull();
    }

    @Test
    void rejectsWildcardCorsOrigins() {
        assertThatThrownBy(() -> new SecurityConfig().corsConfigurationSource("*", new MockEnvironment()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("wildcard");
    }

    @Test
    void doesNotAllowLocalOriginsAsFallbackInProduction() {
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");

        var source = new SecurityConfig().corsConfigurationSource("", production);
        var configuration = source.getCorsConfiguration(new MockHttpServletRequest("GET", "/api/auth/login"));

        assertThat(configuration.getAllowedOrigins()).isEmpty();
    }
}
