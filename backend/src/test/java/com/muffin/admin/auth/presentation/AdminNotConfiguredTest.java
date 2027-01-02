package com.muffin.admin.auth.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 관리자 설정이 빠진 채 배포돼도 회원용 API가 내려가지 않아야 한다. */
@SpringBootTest(properties = "muffin.admin.jwt-secret=")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminNotConfiguredTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("관리자 비밀키가 없어도 앱은 정상이고 관리자 로그인만 503이다")
    void appRunsWithoutAdminSecret() throws Exception {
        mockMvc.perform(get("/api/health/readiness")).andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"operator\",\"password\":\"password\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ADMIN_503_001"));
        mockMvc.perform(get("/api/admin/unknown").header("Authorization", "Bearer anything"))
                .andExpect(status().isUnauthorized());
    }
}
