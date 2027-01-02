package com.muffin.admin.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.muffin.admin.audit.domain.AdminAuditLogRepository;
import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.auth.domain.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAuthIntegrationTest {

    private static final String LOGIN_ID = "operator";
    private static final String PASSWORD = "correct-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminRepository adminRepository;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AccessTokenProvider accessTokenProvider;

    @BeforeEach
    void setUp() {
        cleanUp();
        adminRepository.save(Admin.create(LOGIN_ID, passwordEncoder.encode(PASSWORD), "운영자"));
    }

    @AfterEach
    void cleanUp() {
        adminAuditLogRepository.deleteAll();
        adminRepository.deleteAll();
    }

    @Test
    @DisplayName("회원 토큰은 role이 ADMIN이어도 관리자 API에서 거부된다")
    void userTokenIsRejectedOnAdminApi() throws Exception {
        String userToken = accessTokenProvider.issue(1L, "ADMIN");

        mockMvc.perform(get("/api/admin/unknown").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("관리자 토큰으로 관리자 API에는 들어가고 회원 API는 거부된다")
    void adminTokenIsRejectedOnUserApi() throws Exception {
        String accessToken = read(login(PASSWORD), "$.result.accessToken");

        mockMvc.perform(get("/api/admin/unknown").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/investments/asset").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("리프레시 토큰을 액세스 토큰으로 쓸 수 없다")
    void refreshTokenIsRejectedAsAccessToken() throws Exception {
        String refreshToken = read(login(PASSWORD), "$.result.refreshToken");

        mockMvc.perform(get("/api/admin/unknown").header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("5번 틀리면 맞는 비밀번호도 거부된다 (실패 횟수가 롤백되지 않는다)")
    void lockPersistsAfterFailures() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("wrong-password").andExpect(status().isUnauthorized());
        }

        login(PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ADMIN_401_001"));
    }

    @Test
    @DisplayName("없는 아이디와 틀린 비밀번호의 응답이 같다")
    void unknownLoginIdLooksLikeWrongPassword() throws Exception {
        String wrongPassword = login("wrong-password").andReturn().getResponse().getContentAsString();
        String unknownId = loginAs("nobody", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(unknownId).isEqualTo(wrongPassword);
    }

    @Test
    @DisplayName("재발급하면 이전 리프레시 토큰은 쓸 수 없다")
    void reissueRotates() throws Exception {
        String first = read(login(PASSWORD), "$.result.refreshToken");

        String second = read(reissue(first).andExpect(status().isOk()), "$.result.refreshToken");

        reissue(first)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ADMIN_401_002"));
        reissue(second).andExpect(status().isOk());
    }

    @Test
    @DisplayName("비활성화하면 아직 유효한 액세스 토큰도 바로 거부된다")
    void disabledAdminIsRejectedImmediately() throws Exception {
        String accessToken = read(login(PASSWORD), "$.result.accessToken");

        Admin admin = adminRepository.findByLoginId(LOGIN_ID).orElseThrow();
        admin.disable();
        adminRepository.save(admin);

        mockMvc.perform(get("/api/admin/unknown").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
        login(PASSWORD).andExpect(status().isUnauthorized());
    }

    private ResultActions login(String password) throws Exception {
        return loginAs(LOGIN_ID, password);
    }

    private ResultActions loginAs(String loginId, String password) throws Exception {
        return mockMvc.perform(post("/api/admin/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"%s\",\"password\":\"%s\"}".formatted(loginId, password)));
    }

    private ResultActions reissue(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/admin/auth/reissue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
    }

    private static String read(ResultActions actions, String path) throws Exception {
        return JsonPath.read(actions.andReturn().getResponse().getContentAsString(), path);
    }
}
