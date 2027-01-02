package com.muffin.admin.dashboard.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.muffin.admin.common.AdminErrorCode;
import com.muffin.admin.common.AdminException;
import com.muffin.admin.dashboard.presentation.dto.UserDashboardResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserDashboardServiceTest {

    /** UTC로는 1월 2일이지만 KST로는 1월 3일인 시각. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-02T15:30:00Z"), ZoneId.of("Asia/Seoul"));

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 3);

    private final FakeMetrics metrics = new FakeMetrics();
    private final UserDashboardService service = new UserDashboardService(metrics, CLOCK);

    @Test
    @DisplayName("데이터가 없으면 비율은 null이고 모든 날짜가 0으로 채워진다")
    void emptyPeriodHasNullRates() {
        UserDashboardResponse response = service.get(7);

        assertThat(response.onboarding().current()).isNull();
        assertThat(response.onboarding().previous()).isNull();
        assertThat(response.quizAccuracy().current()).isNull();
        assertThat(response.daily()).hasSize(7).allSatisfy(point -> {
            assertThat(point.signups()).isZero();
            assertThat(point.investors()).isZero();
        });
    }

    @Test
    @DisplayName("KST 오늘을 포함한 기간과 바로 앞 같은 길이 기간을 비교한다")
    void comparesWithPreviousPeriod() {
        metrics.signups.put(TODAY, 2L);
        metrics.signups.put(TODAY.minusDays(6), 3L);
        metrics.signups.put(TODAY.minusDays(7), 4L);
        metrics.signups.put(TODAY.minusDays(13), 5L);
        metrics.signups.put(TODAY.minusDays(14), 100L);

        UserDashboardResponse response = service.get(7);

        assertThat(response.from()).isEqualTo(TODAY.minusDays(6));
        assertThat(response.to()).isEqualTo(TODAY);
        assertThat(response.signups().current()).isEqualTo(5);
        assertThat(response.signups().previous()).isEqualTo(9);
        assertThat(response.daily().getLast().signups()).isEqualTo(2);
    }

    @Test
    @DisplayName("7, 30, 90일이 아니면 거절한다")
    void invalidDays() {
        assertThatThrownBy(() -> service.get(8))
                .isInstanceOfSatisfying(AdminException.class, e -> assertThat(e.getErrorCode())
                        .isEqualTo(AdminErrorCode.INVALID_PERIOD));
    }

    private static class FakeMetrics implements UserMetricsRepository {

        private final Map<LocalDate, Long> signups = new HashMap<>();

        @Override
        public long countActiveMembers() {
            return 0;
        }

        @Override
        public Map<LocalDate, Long> dailySignups(LocalDate from, LocalDate to) {
            Map<LocalDate, Long> result = new HashMap<>(signups);
            result.keySet().removeIf(date -> date.isBefore(from) || date.isAfter(to));
            return result;
        }

        @Override
        public Map<LocalDate, Long> dailyWithdrawals(LocalDate from, LocalDate to) {
            return Map.of();
        }

        @Override
        public Map<LocalDate, Long> dailyQuizParticipants(LocalDate from, LocalDate to) {
            return Map.of();
        }

        @Override
        public Map<LocalDate, Long> dailyInvestors(LocalDate from, LocalDate to) {
            return Map.of();
        }

        @Override
        public Map<LocalDate, Long> dailyScraps(LocalDate from, LocalDate to) {
            return Map.of();
        }

        @Override
        public long distinctQuizParticipants(LocalDate from, LocalDate to) {
            return 0;
        }

        @Override
        public long distinctInvestors(LocalDate from, LocalDate to) {
            return 0;
        }

        @Override
        public Ratio onboarding(LocalDate from, LocalDate to) {
            return new Ratio(0, 0);
        }

        @Override
        public Ratio quizAccuracy(LocalDate from, LocalDate to) {
            return new Ratio(0, 0);
        }
    }
}
