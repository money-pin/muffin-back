package com.muffin.admin.dashboard.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.muffin.admin.dashboard.application.UserMetricsRepository.Ratio;
import com.muffin.global.config.JpaAuditingConfig;
import com.muffin.global.config.QueryDslConfig;
import com.muffin.investment.domain.investment.Investment;
import com.muffin.quiz.domain.quizsession.QuizSession;
import com.muffin.scrap.domain.Scrap;
import com.muffin.user.domain.User;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
@Import({QueryDslConfig.class, UserMetricsRepositoryImpl.class, JpaAuditingConfig.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserMetricsRepositoryTest {

    private static final LocalDate DAY_1 = LocalDate.of(2027, 1, 1);
    private static final LocalDate DAY_2 = LocalDate.of(2027, 1, 2);

    @Autowired
    private UserMetricsRepositoryImpl metrics;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("자정 직전과 직후 가입은 각각 그날 한 번씩만 잡힌다")
    void signupAtMidnightBoundary() {
        persistUser(LocalDateTime.of(2027, 1, 1, 23, 59, 59, 999_999_000));
        persistUser(LocalDateTime.of(2027, 1, 2, 0, 0));

        assertThat(metrics.dailySignups(DAY_1, DAY_2)).isEqualTo(Map.of(DAY_1, 1L, DAY_2, 1L));
        assertThat(metrics.dailySignups(DAY_2, DAY_2)).isEqualTo(Map.of(DAY_2, 1L));
        assertThat(metrics.dailySignups(DAY_1, DAY_1)).isEqualTo(Map.of(DAY_1, 1L));
    }

    @Test
    @DisplayName("탈퇴한 회원은 가입 수에는 남고 현재 회원과 온보딩에서는 빠진다")
    void withdrawnMemberStillCountsAsSignup() {
        Long userId = persistUser(DAY_1.atTime(10, 0));
        em.getEntityManager()
                .createNativeQuery("UPDATE member SET status = 'WITHDRAWN', deleted_at = ? WHERE user_id = ?")
                .setParameter(1, DAY_2.atTime(9, 0))
                .setParameter(2, userId)
                .executeUpdate();

        assertThat(metrics.dailySignups(DAY_1, DAY_2)).isEqualTo(Map.of(DAY_1, 1L));
        assertThat(metrics.dailyWithdrawals(DAY_1, DAY_2)).isEqualTo(Map.of(DAY_2, 1L));
        assertThat(metrics.countActiveMembers()).isZero();
        assertThat(metrics.onboarding(DAY_1, DAY_2)).isEqualTo(new Ratio(0, 0));
    }

    @Test
    @DisplayName("온보딩 완료율은 기간 안 가입자만 센다")
    void onboardingCountsSignupsInPeriod() {
        Long completed = persistUser(DAY_2.atTime(10, 0));
        persistUser(DAY_2.atTime(11, 0));
        persistUser(DAY_1.atTime(10, 0));
        em.getEntityManager()
                .createNativeQuery("UPDATE member SET onboarding_completed = true WHERE user_id = ?")
                .setParameter(1, completed)
                .executeUpdate();

        assertThat(metrics.onboarding(DAY_2, DAY_2)).isEqualTo(new Ratio(1, 2));
    }

    @Test
    @DisplayName("이틀 연속 참여한 회원은 일별로는 1명씩, 기간으로는 1명이다")
    void participantsAreDistinctAcrossDays() {
        em.persist(QuizSession.start(1L, 10L, DAY_1, 3));
        em.persist(QuizSession.start(1L, 11L, DAY_2, 3));
        em.persist(Investment.confirm(1L, DAY_1));
        em.persist(Investment.confirm(1L, DAY_2));
        em.flush();

        assertThat(metrics.dailyQuizParticipants(DAY_1, DAY_2)).isEqualTo(Map.of(DAY_1, 1L, DAY_2, 1L));
        assertThat(metrics.distinctQuizParticipants(DAY_1, DAY_2)).isEqualTo(1);
        assertThat(metrics.dailyInvestors(DAY_1, DAY_2)).isEqualTo(Map.of(DAY_1, 1L, DAY_2, 1L));
        assertThat(metrics.distinctInvestors(DAY_1, DAY_2)).isEqualTo(1);
    }

    @Test
    @DisplayName("투자하지 않은 기록은 참여자로 세지 않는다")
    void noInvestIsExcluded() {
        em.persistAndFlush(Investment.noInvest(1L, DAY_1));

        assertThat(metrics.dailyInvestors(DAY_1, DAY_1)).isEmpty();
        assertThat(metrics.distinctInvestors(DAY_1, DAY_1)).isZero();
    }

    @Test
    @DisplayName("정답률은 기간 안 답안 중 정답 비율이다")
    void quizAccuracyCountsAnswersInPeriod() {
        QuizSession session = QuizSession.start(1L, 10L, DAY_1, 3);
        session.recordAttempt(100L, 1000L, true, 1_000L, DAY_1.atTime(12, 0));
        session.recordAttempt(101L, 1001L, false, 1_000L, DAY_1.atTime(12, 1));
        em.persistAndFlush(session);

        assertThat(metrics.quizAccuracy(DAY_1, DAY_1)).isEqualTo(new Ratio(1, 2));
        assertThat(metrics.quizAccuracy(DAY_2, DAY_2).value()).isNull();
    }

    @Test
    @DisplayName("스크랩은 생긴 날짜로 센다")
    void scrapsByCreatedDate() {
        Scrap scrap = em.persistAndFlush(Scrap.create(1L, 1L));
        em.getEntityManager()
                .createNativeQuery("UPDATE scrap SET created_at = ? WHERE scrap_id = ?")
                .setParameter(1, DAY_1.atTime(23, 0))
                .setParameter(2, scrap.getId())
                .executeUpdate();

        assertThat(metrics.dailyScraps(DAY_1, DAY_2)).isEqualTo(Map.of(DAY_1, 1L));
    }

    private Long persistUser(LocalDateTime createdAt) {
        Long id = em.persistAndFlush(User.register(null, UUID.randomUUID().toString(), null, null))
                .getUserId();
        em.getEntityManager()
                .createNativeQuery("UPDATE member SET created_at = ? WHERE user_id = ?")
                .setParameter(1, createdAt)
                .setParameter(2, id)
                .executeUpdate();
        return id;
    }
}
