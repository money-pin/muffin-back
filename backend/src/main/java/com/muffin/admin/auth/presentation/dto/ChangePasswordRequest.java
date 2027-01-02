package com.muffin.admin.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ChangePasswordRequest(
        @NotBlank(message = "현재 비밀번호를 입력해주세요.") String currentPassword,
        @NotNull(message = "새 비밀번호를 입력해주세요.") @Pattern(regexp = AdminPasswordRule.REGEX, message = AdminPasswordRule.MESSAGE) String newPassword) {}
