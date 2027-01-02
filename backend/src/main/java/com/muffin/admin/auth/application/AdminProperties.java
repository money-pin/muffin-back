package com.muffin.admin.auth.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code muffin.admin.*} 설정값 바인딩.
 *
 * @param jwtSecret 회원용과 다른 비밀키. 비어 있으면 앱은 그대로 뜨고 관리자 로그인만 막힌다
 * @param bootstrap 관리자가 한 명도 없을 때 만들 첫 계정
 */
@ConfigurationProperties(prefix = "muffin.admin")
public record AdminProperties(
        String jwtSecret, Duration accessTokenTtl, Duration refreshTokenTtl, Bootstrap bootstrap) {

    public record Bootstrap(String loginId, String passwordHash) {}
}
