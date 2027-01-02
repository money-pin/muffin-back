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
import java.util.concurrent.Semaphore;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AdminAuthService {

    /** 동시에 처리할 로그인 수. BCrypt가 CPU를 많이 써서, 누구나 부를 수 있는 로그인이 서버를 독차지하지 않게 한다. */
    private static final int MAX_CONCURRENT_LOGINS = 2;

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminJwtProvider adminJwtProvider;
    private final AdminAuditLogger adminAuditLogger;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final Semaphore loginPermits = new Semaphore(MAX_CONCURRENT_LOGINS);

    /** 없는 아이디도 비밀번호 비교만큼 시간을 쓰게 해서, 응답 시간으로 아이디가 있는지 알아낼 수 없게 한다. */
    private final String dummyPasswordHash;

    public AdminAuthService(
            AdminRepository adminRepository,
            PasswordEncoder passwordEncoder,
            AdminJwtProvider adminJwtProvider,
            AdminAuditLogger adminAuditLogger,
            TransactionTemplate transactionTemplate,
            Clock clock) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminJwtProvider = adminJwtProvider;
        this.adminAuditLogger = adminAuditLogger;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("no-such-admin");
    }

    /**
     * 비밀번호 비교는 오래 걸리므로 트랜잭션 밖에서 한다. 안에서 하면 로그인 요청이 몰릴 때 DB 연결을 모두 붙잡아 회원용 API까지 느려진다.
     */
    public AdminTokenResponse login(String loginId, String password) {
        requireConfigured();
        if (!loginPermits.tryAcquire()) {
            throw new AdminException(AdminErrorCode.TOO_MANY_LOGINS);
        }
        try {
            String passwordHash = adminRepository
                    .findByLoginId(loginId)
                    .map(Admin::getPasswordHash)
                    .orElse(null);
            boolean matches =
                    passwordEncoder.matches(password, passwordHash == null ? dummyPasswordHash : passwordHash);
            if (passwordHash == null) {
                throw new AdminException(AdminErrorCode.LOGIN_FAILED);
            }
            // 예외는 커밋한 뒤에 던진다. 안에서 던지면 롤백되어 실패 횟수가 저장되지 않는다.
            AdminTokenResponse response =
                    transactionTemplate.execute(status -> completeLogin(loginId, passwordHash, matches));
            if (response == null) {
                throw new AdminException(AdminErrorCode.LOGIN_FAILED);
            }
            return response;
        } finally {
            loginPermits.release();
        }
    }

    /** 비교하는 사이 계정이 잠기거나 비밀번호가 바뀔 수 있으므로 행을 잠그고 다시 확인한다. 실패하면 null. */
    private AdminTokenResponse completeLogin(String loginId, String comparedHash, boolean matches) {
        LocalDateTime now = LocalDateTime.now(clock);
        Admin admin = adminRepository.findByLoginIdForUpdate(loginId).orElse(null);
        if (admin == null
                || !admin.isEnabled()
                || admin.isLocked(now)
                || !admin.getPasswordHash().equals(comparedHash)) {
            return null;
        }
        if (!matches) {
            admin.recordLoginFailure(now);
            return null;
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
