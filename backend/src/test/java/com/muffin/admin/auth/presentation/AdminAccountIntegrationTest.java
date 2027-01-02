package com.muffin.admin.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.muffin.admin.audit.domain.AdminAuditLog;
import com.muffin.admin.audit.domain.AdminAuditLogRepository;
import com.muffin.admin.audit.domain.AuditAction;
import com.muffin.admin.auth.application.AdminAccountService;
import com.muffin.admin.auth.domain.Admin;
import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.admin.auth.infrastructure.AdminJwtProvider;
import com.muffin.admin.auth.presentation.dto.UpdateAdminRequest;
import com.muffin.global.apiPayload.exception.GeneralException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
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
class AdminAccountIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminRepository adminRepository;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdminJwtProvider adminJwtProvider;

    @Autowired
    private AdminAccountService adminAccountService;

    @Autowired
    private Clock clock;

    private Long actorId;
    private String bearer;

    @BeforeEach
    void setUp() {
        cleanUp();
        actorId = adminRepository
                .save(Admin.create("operator", passwordEncoder.encode("operator-password"), "운영자"))
                .getId();
        bearer = "Bearer " + adminJwtProvider.issueAccessToken(actorId);
    }

    @AfterEach
    void cleanUp() {
        adminAuditLogRepository.deleteAll();
        adminRepository.deleteAll();
    }

    @Test
    @DisplayName("관리자를 만들면 이력이 남고 비밀번호는 남지 않는다")
    void createAdminWritesAuditWithoutPassword() throws Exception {
        createAdmin("new-admin", "secret-password").andExpect(status().isOk());

        List<AdminAuditLog> logs = adminAuditLogRepository.findAll();
        assertThat(logs).singleElement().satisfies(log -> {
            assertThat(log.getAction()).isEqualTo(AuditAction.CREATE);
            assertThat(log.getAdminId()).isEqualTo(actorId);
            assertThat(log.getAfterData()).contains("new-admin").doesNotContain("secret-password", "$2");
        });
    }

    @Test
    @DisplayName("한글이나 짧은 비밀번호는 400이다")
    void rejectsUnsupportedPasswords() throws Exception {
        createAdmin("new-admin", "가나다라마바사아자차카타").andExpect(status().isBadRequest());
        createAdmin("new-admin", "short").andExpect(status().isBadRequest());

        assertThat(adminRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("자기 자신은 비활성화할 수 없다")
    void cannotDisableSelf() throws Exception {
        update(actorId, "{\"enabled\":false}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ADMIN_400_002"));

        assertThat(adminRepository.findById(actorId).orElseThrow().isEnabled()).isTrue();
    }

    @Test
    @DisplayName("요청하는 사이 비활성화된 관리자는 다른 관리자를 비활성화할 수 없다 (서로 비활성화해 모두 막히는 경우)")
    void disabledActorCannotDisableOthers() {
        Long targetId = adminRepository
                .save(Admin.create("other", passwordEncoder.encode("other-password"), "다른 관리자"))
                .getId();
        Admin actor = adminRepository.findById(actorId).orElseThrow();
        actor.disable();
        adminRepository.save(actor);

        assertThatThrownBy(
                        () -> adminAccountService.update(actorId, targetId, new UpdateAdminRequest(null, false, null)))
                .isInstanceOf(GeneralException.class);

        assertThat(adminRepository.findById(targetId).orElseThrow().isEnabled()).isTrue();
    }

    @Test
    @DisplayName("이미 있는 아이디로는 만들 수 없다")
    void duplicateLoginId() throws Exception {
        createAdmin("operator", "secret-password")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADMIN_409_001"));
    }

    @Test
    @DisplayName("비밀번호를 재설정하면 기존 로그인이 끊긴다")
    void resetPasswordInvalidatesRefreshToken() throws Exception {
        String refreshToken = JsonPath.read(
                mockMvc.perform(post("/api/admin/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"loginId\":\"operator\",\"password\":\"operator-password\"}"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.result.refreshToken");

        update(actorId, "{\"newPassword\":\"brand-new-password\"}").andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/auth/reissue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("바뀐 값이 없으면 이력을 남기지 않는다")
    void noChangeWritesNoAudit() throws Exception {
        update(actorId, "{\"name\":\"운영자\",\"enabled\":true}").andExpect(status().isOk());

        assertThat(adminAuditLogRepository.count()).isZero();
    }

    @Test
    @DisplayName("종료일에 생긴 이력도 조회된다")
    void auditToDateIsInclusive() throws Exception {
        createAdmin("new-admin", "secret-password").andExpect(status().isOk());
        String today = LocalDate.now(clock).toString();

        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("from", today)
                        .param("to", today)
                        .header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalElements").value(1))
                .andExpect(jsonPath("$.result.content[0].adminName").value("운영자"));
    }

    private ResultActions createAdmin(String loginId, String password) throws Exception {
        return mockMvc.perform(post("/api/admin/admins")
                .header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"%s\",\"password\":\"%s\",\"name\":\"새 관리자\"}".formatted(loginId, password)));
    }

    private ResultActions update(Long adminId, String body) throws Exception {
        return mockMvc.perform(patch("/api/admin/admins/" + adminId)
                .header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
