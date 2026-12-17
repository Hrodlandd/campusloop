package com.hrodland.campusloop.service;

import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.nio.charset.StandardCharsets;

@Component
public class BootstrapAccounts implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;
    private final String moderatorEmail;
    private final String moderatorPassword;
    private final String moderatorName;

    public BootstrapAccounts(UserRepository users, PasswordEncoder passwordEncoder,
                             @Value("${app.bootstrap.admin.email:}") String adminEmail,
                             @Value("${app.bootstrap.admin.password:}") String adminPassword,
                             @Value("${app.bootstrap.admin.name:CampusLoop Admin}") String adminName,
                             @Value("${app.bootstrap.moderator.email:}") String moderatorEmail,
                             @Value("${app.bootstrap.moderator.password:}") String moderatorPassword,
                             @Value("${app.bootstrap.moderator.name:CampusLoop Moderator}") String moderatorName) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminName = adminName;
        this.moderatorEmail = moderatorEmail;
        this.moderatorPassword = moderatorPassword;
        this.moderatorName = moderatorName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedAccount(adminEmail, adminPassword, adminName, UserRole.ADMIN);
        seedAccount(moderatorEmail, moderatorPassword, moderatorName, UserRole.MODERATOR);
    }

    private void seedAccount(String configuredEmail, String configuredPassword, String configuredName, UserRole role) {
        boolean hasEmail = !configuredEmail.isBlank();
        boolean hasPassword = !configuredPassword.isBlank();
        if (!hasEmail && !hasPassword) {
            return;
        }
        if (!hasEmail || !hasPassword || configuredPassword.length() < 12
                || configuredPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException(role + " bootstrap requires an email and a password between 12 and 72 characters");
        }

        String email = configuredEmail.trim().toLowerCase(Locale.ROOT);
        if (role != UserRole.ADMIN && !email.matches("^[^@\\s]+@iitu\\.edu\\.kz$")) {
            throw new IllegalStateException(role + " bootstrap requires an @iitu.edu.kz email");
        }
        AppUser existing = users.findByEmail(email).orElse(null);
        if (existing != null) {
            if (existing.getRole() != role) {
                throw new IllegalStateException("Configured " + role + " email is already used by a different account role");
            }
            return;
        }

        users.saveAndFlush(new AppUser(configuredName.trim(), email, passwordEncoder.encode(configuredPassword), role));
    }
}
