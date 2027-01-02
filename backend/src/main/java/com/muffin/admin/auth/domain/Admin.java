package com.muffin.admin.auth.domain;

import com.muffin.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 관리자 웹에 로그인하는 운영진 계정. 앱 회원(User)과 무관하다. */
@Entity
@Getter
@Table(name = "admin", uniqueConstraints = @UniqueConstraint(name = "uk_admin_login_id", columnNames = "login_id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Admin extends BaseEntity {

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "admin_id")
    private Long id;

    @Column(name = "login_id", nullable = false, length = 50)
    private String loginId;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "refresh_token_hash", length = 64)
    private String refreshTokenHash;

    @Column(name = "failed_login_count", nullable = false)
    private int failedLoginCount;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    private Admin(String loginId, String passwordHash, String name) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.name = name;
        this.enabled = true;
    }

    public static Admin create(String loginId, String passwordHash, String name) {
        return new Admin(loginId, passwordHash, name);
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /** 5번째 실패에서 15분간 잠근다. 잠금이 풀리면 다시 5번의 기회를 준다. */
    public void recordLoginFailure(LocalDateTime now) {
        failedLoginCount++;
        if (failedLoginCount >= MAX_LOGIN_FAILURES) {
            lockedUntil = now.plus(LOCK_DURATION);
            failedLoginCount = 0;
        }
    }

    public void login(String refreshTokenHash, LocalDateTime now) {
        this.refreshTokenHash = refreshTokenHash;
        this.lastLoginAt = now;
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    public void rotateRefreshToken(String refreshTokenHash) {
        this.refreshTokenHash = refreshTokenHash;
    }

    public void logout() {
        this.refreshTokenHash = null;
    }

    public void rename(String name) {
        this.name = name;
    }

    /** 비밀번호를 바꾸면 기존 로그인을 끊고 잠금도 푼다. */
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.refreshTokenHash = null;
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    public void enable() {
        this.enabled = true;
    }

    public void disable() {
        this.enabled = false;
        this.refreshTokenHash = null;
    }
}
