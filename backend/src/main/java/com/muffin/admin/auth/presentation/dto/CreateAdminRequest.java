package com.muffin.admin.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAdminRequest(
        @NotNull(message = "아이디는 필수입니다.") @Pattern(regexp = "^[a-zA-Z0-9._-]{4,50}$", message = "아이디는 영문·숫자·._- 4~50자여야 합니다.") String loginId,
        @NotNull(message = "비밀번호는 필수입니다.") @Pattern(regexp = AdminPasswordRule.REGEX, message = AdminPasswordRule.MESSAGE) String password,
        @NotBlank(message = "이름은 필수입니다.") @Size(max = 50, message = "이름은 50자 이하여야 합니다.") String name) {}
