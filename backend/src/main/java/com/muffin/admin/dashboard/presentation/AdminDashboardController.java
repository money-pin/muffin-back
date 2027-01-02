package com.muffin.admin.dashboard.presentation;

import com.muffin.admin.dashboard.application.UserDashboardService;
import com.muffin.admin.dashboard.presentation.dto.UserDashboardResponse;
import com.muffin.global.apiPayload.ApiResponse;
import com.muffin.global.apiPayload.code.GeneralSuccessCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin", description = "관리자 웹 전용 API")
@RestController
@RequiredArgsConstructor
public class AdminDashboardController {

    private final UserDashboardService userDashboardService;

    @Operation(summary = "회원 지표", description = "오늘을 포함한 최근 7, 30, 90일. 바로 앞 같은 길이 기간과 비교한다.")
    @GetMapping("/api/admin/dashboard/users")
    public ApiResponse<UserDashboardResponse> getUserDashboard(@RequestParam(defaultValue = "7") int days) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, userDashboardService.get(days));
    }
}
