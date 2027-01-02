package com.muffin.admin.auth.presentation;

import com.muffin.admin.auth.application.AdminAccountService;
import com.muffin.admin.auth.presentation.dto.AdminInfoResponse;
import com.muffin.admin.auth.presentation.dto.ChangePasswordRequest;
import com.muffin.admin.auth.presentation.dto.CreateAdminRequest;
import com.muffin.admin.auth.presentation.dto.UpdateAdminRequest;
import com.muffin.global.apiPayload.ApiResponse;
import com.muffin.global.apiPayload.code.GeneralSuccessCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin", description = "관리자 웹 전용 API")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    @Operation(summary = "내 관리자 정보")
    @GetMapping("/me")
    public ApiResponse<AdminInfoResponse> getMe(@Parameter(hidden = true) @AuthenticationPrincipal Long adminId) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, adminAccountService.getAdmin(adminId));
    }

    @Operation(summary = "내 비밀번호 변경", description = "바꾸면 리프레시 토큰이 무효가 된다.")
    @PatchMapping("/me/password")
    public ApiResponse<Void> changeMyPassword(
            @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
            @Valid @RequestBody ChangePasswordRequest request) {
        adminAccountService.changeMyPassword(adminId, request);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @Operation(summary = "관리자 목록")
    @GetMapping("/admins")
    public ApiResponse<List<AdminInfoResponse>> getAdmins() {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, adminAccountService.getAdmins());
    }

    @Operation(summary = "관리자 생성")
    @PostMapping("/admins")
    public ApiResponse<AdminInfoResponse> createAdmin(
            @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
            @Valid @RequestBody CreateAdminRequest request) {
        return ApiResponse.onSuccess(GeneralSuccessCode.CREATED, adminAccountService.create(adminId, request));
    }

    @Operation(summary = "관리자 수정", description = "이름, 활성 여부, 비밀번호를 바꾼다. 자기 자신은 비활성화할 수 없다.")
    @PatchMapping("/admins/{targetAdminId}")
    public ApiResponse<AdminInfoResponse> updateAdmin(
            @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
            @PathVariable Long targetAdminId,
            @Valid @RequestBody UpdateAdminRequest request) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, adminAccountService.update(adminId, targetAdminId, request));
    }
}
