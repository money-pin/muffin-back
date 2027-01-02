package com.muffin.admin.auth.presentation.dto;

import com.muffin.admin.auth.domain.Admin;
import java.time.LocalDateTime;

public record AdminInfoResponse(
        Long adminId,
        String loginId,
        String name,
        boolean enabled,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt) {

    public static AdminInfoResponse from(Admin admin) {
        return new AdminInfoResponse(
                admin.getId(),
                admin.getLoginId(),
                admin.getName(),
                admin.isEnabled(),
                admin.getLastLoginAt(),
                admin.getCreatedAt());
    }
}
