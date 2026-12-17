package com.hrodland.campusloop.service;

import com.hrodland.campusloop.dto.AdminUserResponse;
import com.hrodland.campusloop.exception.BusinessException;
import com.hrodland.campusloop.exception.ResourceNotFoundException;
import com.hrodland.campusloop.model.AppUser;
import com.hrodland.campusloop.model.UserRole;
import com.hrodland.campusloop.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminUserService {
    private final UserRepository users;

    public AdminUserService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> getUsers(String adminEmail, Pageable pageable) {
        requireAdmin(adminEmail);
        return users.findAll(pageable).map(this::toResponse);
    }

    @Transactional
    public AdminUserResponse ban(String adminEmail, Long userId) {
        requireAdmin(adminEmail);
        AppUser user = findUser(userId);
        if (user.getRole() == UserRole.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Administrator accounts cannot be banned");
        }
        user.setBanned(true);
        return toResponse(user);
    }

    @Transactional
    public AdminUserResponse unban(String adminEmail, Long userId) {
        requireAdmin(adminEmail);
        AppUser user = findUser(userId);
        user.setBanned(false);
        return toResponse(user);
    }

    private AppUser requireAdmin(String email) {
        AppUser admin = users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Administrator not found"));
        if (admin.getRole() != UserRole.ADMIN || admin.isBanned()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Only active admins can manage users");
        }
        return admin;
    }

    private AppUser findUser(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private AdminUserResponse toResponse(AppUser user) {
        return new AdminUserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
                user.isBanned(), user.getCreatedAt());
    }
}
