package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.AuthResponse;
import com.hrodland.campusloop.dto.LoginRequest;
import com.hrodland.campusloop.dto.ProfileResponse;
import com.hrodland.campusloop.dto.RegisterRequest;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository users;
    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, UserDetailsService userDetailsService,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (!email.matches("^[^@\\s]+@iitu\\.edu\\.kz$")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Use your @iitu.edu.kz university email");
        }
        if (users.existsByEmail(email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        AppUser user = new AppUser(request.fullName().trim(), email, passwordEncoder.encode(request.password()));
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        return createAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        UserDetails details;
        try {
            details = userDetailsService.loadUserByUsername(email);
        } catch (org.springframework.security.core.userdetails.UsernameNotFoundException exception) {
            throw new BadCredentialsException("Invalid email or password");
        }
        if (!details.isEnabled()) {
            throw new BadCredentialsException("Invalid email or password");
        }
        if (!passwordEncoder.matches(request.password(), details.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return createAuthResponse(users.findByEmail(email).orElseThrow());
    }

    private AuthResponse createAuthResponse(AppUser user) {
        JwtService.IssuedToken token = jwtService.issue(user.getEmail(), user.getRole().name());
        return new AuthResponse(token.value(), "Bearer", token.expiresAt(),
                new ProfileResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
                        user.getCreatedAt(), user.getBio(), profileImageUrl(user)));
    }

    private String profileImageUrl(AppUser user) {
        return user.getProfileImageFilename() == null
                ? null
                : "/api/users/" + user.getId() + "/profile-image";
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
