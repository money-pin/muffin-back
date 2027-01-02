package com.muffin.admin.audit.application;

import com.muffin.admin.audit.domain.AdminAuditLog;
import com.muffin.admin.audit.domain.AdminAuditLogRepository;
import com.muffin.admin.audit.domain.AuditTargetType;
import com.muffin.admin.audit.presentation.dto.AuditLogResponse;
import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.admin.common.AdminPageResponse;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAuditQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminAuditLogRepository adminAuditLogRepository;
    private final AdminRepository adminRepository;

    /** 조건에 맞는 이력을 최신순으로 조회한다. {@code from}과 {@code to}는 그날을 포함한다. */
    @Transactional(readOnly = true)
    public AdminPageResponse<AuditLogResponse> search(
            AuditTargetType targetType, Long targetId, Long adminId, LocalDate from, LocalDate to, int page, int size) {
        Specification<AdminAuditLog> condition = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (targetType != null) {
                predicates.add(cb.equal(root.get("targetType"), targetType));
            }
            if (targetId != null) {
                predicates.add(cb.equal(root.get("targetId"), targetId));
            }
            if (adminId != null) {
                predicates.add(cb.equal(root.get("adminId"), adminId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay()));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "id"));
        Page<AdminAuditLog> logs = adminAuditLogRepository.findAll(condition, pageRequest);

        Map<Long, String> adminNames =
                adminRepository.findAll().stream().collect(Collectors.toMap(Admin::getId, Admin::getName));
        return AdminPageResponse.of(logs, log -> AuditLogResponse.of(log, adminNames.get(log.getAdminId())));
    }
}
