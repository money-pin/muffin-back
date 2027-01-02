package com.muffin.admin.auth.presentation;

import com.muffin.admin.auth.application.AdminAuthService;
import com.muffin.admin.auth.presentation.dto.AdminLoginRequest;
import com.muffin.admin.auth.presentation.dto.AdminReissueRequest;
import com.muffin.admin.auth.presentation.dto.AdminTokenResponse;
import com.muffin.global.apiPayload.ApiResponse;
import com.muffin.global.apiPayload.code.GeneralSuccessCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin", description = "관리자 웹 전용 API")
@RestController
@RequestMapping("/api/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    @Operation(summary = "관리자 로그인", description = "5번 틀리면 15분간 잠긴다. 실패 사유는 구분하지 않는다.")
    @PostMapping("/login")
    public ApiResponse<AdminTokenResponse> login(@Valid @RequestBody AdminLoginRequest request) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, adminAuthService.login(request.loginId(), request.password()));
    }

    @Operation(summary = "관리자 토큰 재발급", description = "이전 리프레시 토큰은 무효가 된다.")
    @PostMapping("/reissue")
    public ApiResponse<AdminTokenResponse> reissue(@Valid @RequestBody AdminReissueRequest request) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, adminAuthService.reissue(request.refreshToken()));
    }

    @Operation(summary = "관리자 로그아웃")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Parameter(hidden = true) @AuthenticationPrincipal Long adminId) {
        adminAuthService.logout(adminId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }
}
