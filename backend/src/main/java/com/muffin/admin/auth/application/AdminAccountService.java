package com.muffin.admin.auth.application;

import com.muffin.admin.audit.application.AdminAuditLogger;
import com.muffin.admin.audit.domain.AuditAction;
import com.muffin.admin.audit.domain.AuditTargetType;
import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.admin.auth.presentation.dto.AdminInfoResponse;
import com.muffin.admin.auth.presentation.dto.ChangePasswordRequest;
import com.muffin.admin.auth.presentation.dto.CreateAdminRequest;
import com.muffin.admin.auth.presentation.dto.UpdateAdminRequest;
import com.muffin.admin.common.AdminErrorCode;
import com.muffin.admin.common.AdminException;
import com.muffin.global.apiPayload.code.GeneralErrorCode;
import com.muffin.global.apiPayload.exception.GeneralException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAccountService {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminAuditLogger adminAuditLogger;

    @Transactional(readOnly = true)
    public List<AdminInfoResponse> getAdmins() {
        return adminRepository.findAllByOrderByIdAsc().stream()
                .map(AdminInfoResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminInfoResponse getAdmin(Long adminId) {
        return adminRepository
                .findById(adminId)
                .map(AdminInfoResponse::from)
                .orElseThrow(() -> new AdminException(AdminErrorCode.ADMIN_NOT_FOUND));
    }

    @Transactional
    public AdminInfoResponse create(Long actorId, CreateAdminRequest request) {
        if (adminRepository.existsByLoginId(request.loginId())) {
            throw new AdminException(AdminErrorCode.DUPLICATE_LOGIN_ID);
        }
        Admin admin;
        try {
            admin = adminRepository.saveAndFlush(Admin.create(
                    request.loginId(),
                    passwordEncoder.encode(request.password()),
                    request.name().strip()));
        } catch (DataIntegrityViolationException e) {
            // 동시에 같은 아이디를 만들면 위 검사를 함께 통과하고 uk_admin_login_id에서 걸린다.
            throw new AdminException(AdminErrorCode.DUPLICATE_LOGIN_ID);
        }
        adminAuditLogger.log(
                actorId,
                AuditAction.CREATE,
                AuditTargetType.ADMIN,
                admin.getId(),
                null,
                Map.of("loginId", admin.getLoginId(), "name", admin.getName()));
        return AdminInfoResponse.from(admin);
    }

    @Transactional
    public AdminInfoResponse update(Long actorId, Long adminId, UpdateAdminRequest request) {
        Admin admin = getTargetForUpdate(actorId, adminId);
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();

        if (request.name() != null && !request.name().isBlank()) {
            String name = request.name().strip();
            if (!name.equals(admin.getName())) {
                before.put("name", admin.getName());
                after.put("name", name);
                admin.rename(name);
            }
        }
        if (request.enabled() != null && request.enabled() != admin.isEnabled()) {
            if (!request.enabled() && actorId.equals(adminId)) {
                throw new AdminException(AdminErrorCode.SELF_DISABLE);
            }
            before.put("enabled", admin.isEnabled());
            after.put("enabled", request.enabled());
            if (request.enabled()) {
                admin.enable();
            } else {
                admin.disable();
            }
        }
        if (request.newPassword() != null) {
            admin.changePassword(passwordEncoder.encode(request.newPassword()));
            after.put("password", "reset");
        }

        if (!after.isEmpty()) {
            adminAuditLogger.log(
                    actorId,
                    AuditAction.UPDATE,
                    AuditTargetType.ADMIN,
                    adminId,
                    before.isEmpty() ? null : before,
                    after);
        }
        return AdminInfoResponse.from(admin);
    }

    @Transactional
    public void changeMyPassword(Long adminId, ChangePasswordRequest request) {
        Admin admin = getForUpdate(adminId);
        if (!passwordEncoder.matches(request.currentPassword(), admin.getPasswordHash())) {
            throw new AdminException(AdminErrorCode.PASSWORD_MISMATCH);
        }
        admin.changePassword(passwordEncoder.encode(request.newPassword()));
        adminAuditLogger.log(
                adminId, AuditAction.UPDATE, AuditTargetType.ADMIN, adminId, null, Map.of("password", "reset"));
    }

    /** 두 관리자가 동시에 서로를 비활성화해 아무도 로그인할 수 없게 되지 않도록, 요청한 관리자도 잠그고 다시 확인한다. */
    private Admin getTargetForUpdate(Long actorId, Long targetId) {
        Map<Long, Admin> admins = adminRepository.findAllByIdForUpdate(List.of(actorId, targetId)).stream()
                .collect(Collectors.toMap(Admin::getId, Function.identity()));
        Admin actor = admins.get(actorId);
        if (actor == null || !actor.isEnabled()) {
            throw new GeneralException(GeneralErrorCode.UNAUTHORIZED);
        }
        Admin target = admins.get(targetId);
        if (target == null) {
            throw new AdminException(AdminErrorCode.ADMIN_NOT_FOUND);
        }
        return target;
    }

    private Admin getForUpdate(Long adminId) {
        return adminRepository
                .findByIdForUpdate(adminId)
                .orElseThrow(() -> new AdminException(AdminErrorCode.ADMIN_NOT_FOUND));
    }
}
