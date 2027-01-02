package com.muffin.admin.auth.application;

import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 관리자가 한 명도 없을 때 설정값으로 첫 계정을 만든다. 이후 계정은 관리자 웹에서 만든다.
 *
 * <p>운영 DB에 직접 접속할 수 없어 SQL로 넣는 대신 이 방식을 쓴다. 실패해도 앱 기동을 막지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    /** 잘못된 해시로 만들면 아무도 로그인할 수 없고 다음 기동에도 다시 만들지 않으므로 형식을 끝까지 본다. */
    private static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]\\$(0[4-9]|[12]\\d|3[01])\\$[./A-Za-z0-9]{53}$");

    private static final String DEFAULT_NAME = "관리자";

    private final AdminProperties properties;
    private final AdminRepository adminRepository;

    @Override
    public void run(ApplicationArguments args) {
        AdminProperties.Bootstrap bootstrap = properties.bootstrap();
        if (bootstrap == null || isBlank(bootstrap.loginId()) || isBlank(bootstrap.passwordHash())) {
            return;
        }
        if (!BCRYPT.matcher(bootstrap.passwordHash()).matches()) {
            log.warn("ADMIN_BOOTSTRAP_PASSWORD_HASH가 BCrypt 해시가 아니라 첫 관리자를 만들지 않습니다.");
            return;
        }
        try {
            if (adminRepository.count() > 0) {
                return;
            }
            adminRepository.save(Admin.create(bootstrap.loginId(), bootstrap.passwordHash(), DEFAULT_NAME));
            log.info("첫 관리자 계정을 만들었습니다. ADMIN_BOOTSTRAP_* 값은 이제 지워도 됩니다.");
        } catch (RuntimeException e) {
            log.error("첫 관리자 계정을 만들지 못했습니다.", e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
