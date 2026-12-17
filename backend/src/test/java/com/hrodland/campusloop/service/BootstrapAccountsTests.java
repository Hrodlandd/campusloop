package com.hrodland.campusloop.service;

import com.hrodland.campusloop.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class BootstrapAccountsTests {
    @Test
    void rejectsBootstrapPasswordOverBcryptUtf8ByteLimit() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        BootstrapAccounts bootstrap = new BootstrapAccounts(users, passwordEncoder,
                "admin@campus.test", "я".repeat(37), "Admin",
                "", "", "Moderator");

        assertThatThrownBy(() -> bootstrap.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("12 and 72");
        verifyNoInteractions(users, passwordEncoder);
    }
}
