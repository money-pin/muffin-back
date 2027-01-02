package com.muffin.admin.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 3, 10, 0);

    @Test
    @DisplayName("비밀번호를 5번 틀리면 15분간 잠긴다")
    void fiveFailuresLockFor15Minutes() {
        Admin admin = Admin.create("muffin", "hash", "운영자");

        fail(admin, 4);
        assertThat(admin.isLocked(NOW)).isFalse();

        fail(admin, 1);
        assertThat(admin.isLocked(NOW)).isTrue();
        assertThat(admin.isLocked(NOW.plusMinutes(15).minusNanos(1))).isTrue();
        assertThat(admin.isLocked(NOW.plusMinutes(15))).isFalse();
    }

    @Test
    @DisplayName("로그인에 성공하면 실패 횟수를 지운다")
    void loginClearsFailures() {
        Admin admin = Admin.create("muffin", "hash", "운영자");
        fail(admin, 4);

        admin.login("refresh-hash", NOW);
        fail(admin, 1);

        assertThat(admin.isLocked(NOW)).isFalse();
        assertThat(admin.getLastLoginAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("비활성화하면 리프레시 토큰도 지운다")
    void disableClearsRefreshToken() {
        Admin admin = Admin.create("muffin", "hash", "운영자");
        admin.login("refresh-hash", NOW);

        admin.disable();

        assertThat(admin.isEnabled()).isFalse();
        assertThat(admin.getRefreshTokenHash()).isNull();
    }

    private static void fail(Admin admin, int times) {
        for (int i = 0; i < times; i++) {
            admin.recordLoginFailure(NOW);
        }
    }
}
