package com.muffin.admin.audit.presentation.dto;

import com.muffin.admin.audit.domain.AdminAuditLog;
import com.muffin.admin.audit.domain.AuditAction;
import com.muffin.admin.audit.domain.AuditTargetType;
import java.time.LocalDateTime;

/**
 * @param before 바꾸기 전 값(JSON 문자열). 없으면 null
 * @param after 바꾼 뒤 값(JSON 문자열). 없으면 null
 */
public record AuditLogResponse(
        Long auditLogId,
        Long adminId,
        String adminName,
        AuditAction action,
        AuditTargetType targetType,
        Long targetId,
        String before,
        String after,
        LocalDateTime createdAt) {

    public static AuditLogResponse of(AdminAuditLog log, String adminName) {
        return new AuditLogResponse(
                log.getId(),
                log.getAdminId(),
                adminName,
                log.getAction(),
                log.getTargetType(),
                log.getTargetId(),
                log.getBeforeData(),
                log.getAfterData(),
                log.getCreatedAt());
    }
}
