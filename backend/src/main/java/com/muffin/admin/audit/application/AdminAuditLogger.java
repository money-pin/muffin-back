package com.muffin.admin.audit.application;

import com.muffin.admin.audit.domain.AdminAuditLog;
import com.muffin.admin.audit.domain.AdminAuditLogRepository;
import com.muffin.admin.audit.domain.AuditAction;
import com.muffin.admin.audit.domain.AuditTargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * 관리자 변경 이력을 남긴다. 호출한 서비스의 트랜잭션에 참여하므로 변경이 롤백되면 이력도 함께 사라진다.
 *
 * <p>비밀번호와 토큰은 넘기지 않는다.
 */
@Component
@RequiredArgsConstructor
public class AdminAuditLogger {

    private final AdminAuditLogRepository adminAuditLogRepository;
    private final JsonMapper jsonMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void log(
            Long adminId, AuditAction action, AuditTargetType targetType, Long targetId, Object before, Object after) {
        adminAuditLogRepository.save(
                AdminAuditLog.of(adminId, action, targetType, targetId, toJson(before), toJson(after)));
    }

    private String toJson(Object value) {
        return value == null ? null : jsonMapper.writeValueAsString(value);
    }
}
