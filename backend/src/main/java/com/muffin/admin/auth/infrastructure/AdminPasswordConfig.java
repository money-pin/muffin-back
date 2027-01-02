package com.muffin.admin.auth.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 웹이 아닌 테스트 컨텍스트에서도 서비스가 뜨도록 보안 체인 설정과 분리해 둔다. */
@Configuration
public class AdminPasswordConfig {

    @Bean
    public PasswordEncoder adminPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
