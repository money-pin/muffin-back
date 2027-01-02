package com.muffin.admin.auth.application;

import com.muffin.admin.audit.application.AdminAuditLogger;
import com.muffin.admin.audit.domain.AuditAction;
import com.muffin.admin.audit.domain.AuditTargetType;
import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.admin.auth.infrastructure.AdminJwtProvider;
import com.muffin.admin.auth.presentation.dto.AdminTokenResponse;
import com.muffin.admin.common.AdminErrorCode;
import com.muffin.admin.common.AdminException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HexFormat;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuthService {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminJwtProvider adminJwtProvider;
    private final AdminAuditLogger adminAuditLogger;
    private final Clock clock;

    /** 없는 아이디도 비밀번호 비교만큼 시간을 쓰게 해서, 응답 시간으로 아이디가 있는지 알아낼 수 없게 한다. */
    private final String dummyPasswordHash;

    public AdminAuthService(
            AdminRepository adminRepository,
            PasswordEncoder passwordEncoder,
            AdminJwtProvider adminJwtProvider,
            AdminAuditLogger adminAuditLogger,
            Clock clock) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminJwtProvider = adminJwtProvider;
        this.adminAuditLogger = adminAuditLogger;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("no-such-admin");
    }

    /** 실패해도 커밋한다. 예외로 롤백되면 실패 횟수가 저장되지 않아 잠금이 동작하지 않는다. */
    @Transactional(noRollbackFor = AdminException.class)
    public AdminTokenResponse login(String loginId, String password) {
        requireConfigured();
        LocalDateTime now = LocalDateTime.now(clock);
        Admin admin = adminRepository.findByLoginIdForUpdate(loginId).orElse(null);
        boolean matches =
                passwordEncoder.matches(password, admin == null ? dummyPasswordHash : admin.getPasswordHash());
        if (admin == null || !admin.isEnabled() || admin.isLocked(now)) {
            throw new AdminException(AdminErrorCode.LOGIN_FAILED);
        }
        if (!matches) {
            admin.recordLoginFailure(now);
            throw new AdminException(AdminErrorCode.LOGIN_FAILED);
        }

        String refreshToken = adminJwtProvider.issueRefreshToken(admin.getId());
        admin.login(hash(refreshToken), now);
        adminAuditLogger.log(admin.getId(), AuditAction.LOGIN, AuditTargetType.ADMIN, admin.getId(), null, null);
        return toResponse(admin, refreshToken);
    }

    /** 리프레시 토큰은 한 번 쓰면 새 것으로 바뀌고 이전 것은 무효가 된다. */
    @Transactional
    public AdminTokenResponse reissue(String refreshToken) {
        requireConfigured();
        Admin admin = adminJwtProvider
                .parseRefreshToken(refreshToken)
                .flatMap(adminRepository::findByIdForUpdate)
                .filter(Admin::isEnabled)
                .filter(found -> isCurrentRefreshToken(found, refreshToken))
                .orElseThrow(() -> new AdminException(AdminErrorCode.INVALID_REFRESH_TOKEN));

        String newRefreshToken = adminJwtProvider.issueRefreshToken(admin.getId());
        admin.rotateRefreshToken(hash(newRefreshToken));
        return toResponse(admin, newRefreshToken);
    }

    @Transactional
    public void logout(Long adminId) {
        adminRepository.findByIdForUpdate(adminId).ifPresent(Admin::logout);
    }

    private void requireConfigured() {
        if (!adminJwtProvider.isConfigured()) {
            throw new AdminException(AdminErrorCode.NOT_CONFIGURED);
        }
    }

    private AdminTokenResponse toResponse(Admin admin, String refreshToken) {
        return new AdminTokenResponse(
                admin.getId(), admin.getName(), adminJwtProvider.issueAccessToken(admin.getId()), refreshToken);
    }

    private static boolean isCurrentRefreshToken(Admin admin, String refreshToken) {
        return admin.getRefreshTokenHash() != null
                && MessageDigest.isEqual(
                        admin.getRefreshTokenHash().getBytes(StandardCharsets.UTF_8),
                        hash(refreshToken).getBytes(StandardCharsets.UTF_8));
    }

    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다.", e);
        }
    }
}
