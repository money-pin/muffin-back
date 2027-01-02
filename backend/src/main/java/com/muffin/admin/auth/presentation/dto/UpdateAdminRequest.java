package com.muffin.admin.auth.presentation.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 바꿀 값만 보낸다. null인 값은 그대로 둔다. */
public record UpdateAdminRequest(
        @Size(max = 50, message = "이름은 50자 이하여야 합니다.") String name,
        Boolean enabled,
        @Pattern(regexp = AdminPasswordRule.REGEX, message = AdminPasswordRule.MESSAGE) String newPassword) {}
