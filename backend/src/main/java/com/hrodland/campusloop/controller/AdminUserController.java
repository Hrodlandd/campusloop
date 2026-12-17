package com.hrodland.campusloop.controller;

import com.hrodland.campusloop.dto.AdminUserResponse;
import com.hrodland.campusloop.service.AdminUserService;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {
    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public Page<AdminUserResponse> users(Authentication authentication,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return adminUserService.getUsers(authentication.getName(), pageable);
    }

    @PostMapping("/{userId}/ban")
    public AdminUserResponse ban(Authentication authentication, @PathVariable Long userId) {
        return adminUserService.ban(authentication.getName(), userId);
    }

    @PostMapping("/{userId}/unban")
    public AdminUserResponse unban(Authentication authentication, @PathVariable Long userId) {
        return adminUserService.unban(authentication.getName(), userId);
    }
}
