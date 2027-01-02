package com.muffin.admin.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import com.muffin.admin.audit.domain.AdminAuditLogRepository;
import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.admin.common.AdminErrorCode;
import com.muffin.admin.common.AdminException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 로그인 요청이 몰려도 회원용 API가 쓸 DB 연결과 CPU를 차지하지 않아야 한다. */
@SpringBootTest
@ActiveProfiles("test")
class AdminLoginLoadTest {

    private static final String PASSWORD = "correct-password";

    @Autowired
    private AdminAuthService adminAuthService;

    @Autowired
    private AdminRepository adminRepository;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @MockitoSpyBean
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        cleanUp();
        adminRepository.save(Admin.create("operator", passwordEncoder.encode(PASSWORD), "운영자"));
    }

    @AfterEach
    void cleanUp() {
        adminAuditLogRepository.deleteAll();
        adminRepository.deleteAll();
    }

    @Test
    @DisplayName("비밀번호를 비교하는 동안 트랜잭션을 잡지 않는다")
    void comparesPasswordOutsideTransaction() {
        AtomicBoolean inTransaction = new AtomicBoolean();
        doAnswer(invocation -> {
                    inTransaction.set(TransactionSynchronizationManager.isActualTransactionActive());
                    return invocation.callRealMethod();
                })
                .when(passwordEncoder)
                .matches(any(), anyString());

        adminAuthService.login("operator", PASSWORD);

        assertThat(inTransaction).isFalse();
    }

    @Test
    @DisplayName("동시에 처리하는 로그인 수를 넘으면 비교하지 않고 바로 429를 준다")
    void rejectsLoginsOverLimit() throws Exception {
        CountDownLatch comparing = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
                    comparing.countDown();
                    release.await(10, TimeUnit.SECONDS);
                    return invocation.callRealMethod();
                })
                .when(passwordEncoder)
                .matches(any(), anyString());

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> adminAuthService.login("operator", PASSWORD));
            var second = executor.submit(() -> adminAuthService.login("operator", PASSWORD));
            try {
                assertThat(comparing.await(10, TimeUnit.SECONDS)).isTrue();
                assertThatThrownBy(() -> adminAuthService.login("operator", PASSWORD))
                        .isInstanceOfSatisfying(AdminException.class, e -> assertThat(e.getErrorCode())
                                .isEqualTo(AdminErrorCode.TOO_MANY_LOGINS));
            } finally {
                release.countDown();
            }
            assertThat(first.get(10, TimeUnit.SECONDS).accessToken()).isNotBlank();
            assertThat(second.get(10, TimeUnit.SECONDS).accessToken()).isNotBlank();
        }
        // 끝난 뒤에는 다시 로그인할 수 있어야 한다.
        assertThat(adminAuthService.login("operator", PASSWORD).accessToken()).isNotBlank();
    }
}
