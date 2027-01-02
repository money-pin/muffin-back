package com.muffin.admin.auth.presentation.dto;

/** 관리자 비밀번호 규칙. BCrypt가 72바이트까지만 받으므로 글자 수와 바이트 수가 같은 문자만 허용한다. */
final class AdminPasswordRule {

    static final String REGEX = "^[\\x21-\\x7E]{10,72}$";
    static final String MESSAGE = "비밀번호는 공백 없는 영문·숫자·특수문자 10~72자여야 합니다.";

    private AdminPasswordRule() {}
}
