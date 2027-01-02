package com.muffin.admin.common;

import com.muffin.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** 관리자 API 에러 코드. */
@Getter
@AllArgsConstructor
public enum AdminErrorCode implements BaseErrorCode {
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "ADMIN_400_001", "현재 비밀번호가 올바르지 않습니다."),
    SELF_DISABLE(HttpStatus.BAD_REQUEST, "ADMIN_400_002", "자기 자신은 비활성화할 수 없습니다."),
    INVALID_PERIOD(HttpStatus.BAD_REQUEST, "ADMIN_400_003", "조회 기간은 7, 30, 90일 중 하나여야 합니다."),

    // 아이디가 있는지, 잠겼는지를 알려주지 않으려고 모든 로그인 실패가 같은 코드를 쓴다.
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "ADMIN_401_001", "아이디 또는 비밀번호가 올바르지 않거나, 여러 번 틀려 잠시 잠긴 계정입니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "ADMIN_401_002", "로그인이 만료되었습니다. 다시 로그인해주세요."),

    ADMIN_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_404_001", "관리자를 찾을 수 없습니다."),
    DUPLICATE_LOGIN_ID(HttpStatus.CONFLICT, "ADMIN_409_001", "이미 사용 중인 아이디입니다."),
    TOO_MANY_LOGINS(HttpStatus.TOO_MANY_REQUESTS, "ADMIN_429_001", "로그인 요청이 많습니다. 잠시 후 다시 시도해주세요."),
    NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "ADMIN_503_001", "관리자 로그인이 아직 설정되지 않았습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
