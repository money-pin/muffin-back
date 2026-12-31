package com.muffin.social;

import io.swagger.v3.oas.annotations.Hidden;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** 인스타그램 자동 게시 전용 읽기 API. 로그인 대신 X-Social-Key 헤더로 인증한다. */
@Hidden
@RestController
public class SocialDailyController {

    private final SocialDailyQueryService queryService;
    private final String apiKey;

    public SocialDailyController(
            SocialDailyQueryService queryService, @Value("${muffin.social.api-key:}") String apiKey) {
        this.queryService = queryService;
        this.apiKey = apiKey;
    }

    @GetMapping("/api/social/daily")
    public ResponseEntity<SocialDailyResponse> getDaily(
            @RequestHeader(name = "X-Social-Key", required = false) String key) {
        // 키가 설정되지 않은 환경에서는 항상 거절한다.
        if (apiKey.isBlank()
                || key == null
                || !MessageDigest.isEqual(
                        apiKey.getBytes(StandardCharsets.UTF_8), key.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(queryService.getDaily());
    }
}
