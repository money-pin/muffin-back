package com.muffin.admin.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.global.config.JpaAuditingConfig;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdminBootstrapTest {

    private static final String HASH = "$2y$10$abcdefghijklmnopqrstuuIh1RrHWa0MUpqAqkaM2yfz9mVn2nTg2";

    @Autowired
    private AdminRepository adminRepository;

    @Test
    @DisplayName("관리자가 없을 때 한 번만 만든다")
    void createsFirstAdminOnce() {
        bootstrap("first", HASH).run(null);
        bootstrap("second", HASH).run(null);

        assertThat(adminRepository.findAll()).extracting(Admin::getLoginId).containsExactly("first");
    }

    @Test
    @DisplayName("BCrypt 해시가 아니거나 값이 비면 만들지 않는다")
    void ignoresInvalidValues() {
        bootstrap("first", "plain-password").run(null);
        bootstrap("first", "$2a$10$tooshort").run(null);
        bootstrap("first", HASH.replace("$10$", "$32$")).run(null);
        bootstrap("first", "").run(null);
        bootstrap("", HASH).run(null);

        assertThat(adminRepository.count()).isZero();
    }

    private AdminBootstrap bootstrap(String loginId, String passwordHash) {
        return new AdminBootstrap(
                new AdminProperties(
                        "",
                        Duration.ofMinutes(30),
                        Duration.ofDays(7),
                        new AdminProperties.Bootstrap(loginId, passwordHash)),
                adminRepository);
    }
}
