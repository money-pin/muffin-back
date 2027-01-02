package com.muffin.admin.audit.domain;

import com.muffin.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 관리자가 무엇을 어떻게 바꿨는지 남기는 이력. 수정하거나 지우지 않는다. */
@Entity
@Getter
@Table(name = "admin_audit_log")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAuditLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "admin_audit_log_id")
    private Long id;

    @Column(name = "admin_id", nullable = false)
    private Long adminId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 30)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 30)
    private AuditTargetType targetType;

    @Column(name = "target_id")
    private Long targetId;

    /** 바꾸기 전 값(JSON). 없으면 null. */
    @Column(name = "before_data", columnDefinition = "text")
    private String beforeData;

    /** 바꾼 뒤 값(JSON). 없으면 null. */
    @Column(name = "after_data", columnDefinition = "text")
    private String afterData;

    private AdminAuditLog(
            Long adminId,
            AuditAction action,
            AuditTargetType targetType,
            Long targetId,
            String beforeData,
            String afterData) {
        this.adminId = adminId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.beforeData = beforeData;
        this.afterData = afterData;
    }

    public static AdminAuditLog of(
            Long adminId,
            AuditAction action,
            AuditTargetType targetType,
            Long targetId,
            String beforeData,
            String afterData) {
        return new AdminAuditLog(adminId, action, targetType, targetId, beforeData, afterData);
    }
}
