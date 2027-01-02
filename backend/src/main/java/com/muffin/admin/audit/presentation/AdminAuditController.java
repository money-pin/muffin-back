package com.muffin.admin.audit.presentation;

import com.muffin.admin.audit.application.AdminAuditQueryService;
import com.muffin.admin.audit.domain.AuditTargetType;
import com.muffin.admin.audit.presentation.dto.AuditLogResponse;
import com.muffin.admin.common.AdminPageResponse;
import com.muffin.global.apiPayload.ApiResponse;
import com.muffin.global.apiPayload.code.GeneralSuccessCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin", description = "관리자 웹 전용 API")
@RestController
@RequiredArgsConstructor
public class AdminAuditController {

    private final AdminAuditQueryService adminAuditQueryService;

    @Operation(summary = "변경 이력 조회", description = "최신순. from과 to는 그날을 포함한다(KST).")
    @GetMapping("/api/admin/audit-logs")
    public ApiResponse<AdminPageResponse<AuditLogResponse>> getAuditLogs(
            @RequestParam(required = false) AuditTargetType targetType,
            @RequestParam(required = false) Long targetId,
            @RequestParam(required = false) Long adminId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                adminAuditQueryService.search(targetType, targetId, adminId, from, to, page, size));
    }
}
