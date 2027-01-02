package com.muffin.admin.dashboard.application;

import com.muffin.admin.common.AdminErrorCode;
import com.muffin.admin.common.AdminException;
import com.muffin.admin.dashboard.application.UserMetricsRepository.Ratio;
import com.muffin.admin.dashboard.presentation.dto.UserDashboardResponse;
import com.muffin.admin.dashboard.presentation.dto.UserDashboardResponse.CountMetric;
import com.muffin.admin.dashboard.presentation.dto.UserDashboardResponse.DailyPoint;
import com.muffin.admin.dashboard.presentation.dto.UserDashboardResponse.RateMetric;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserDashboardService {

    private static final Set<Integer> ALLOWED_DAYS = Set.of(7, 30, 90);

    private final UserMetricsRepository metrics;
    private final Clock clock;

    /** 오늘을 포함한 최근 {@code days}일의 지표를 바로 앞 같은 길이 기간과 함께 조회한다. */
    @Transactional(readOnly = true)
    public UserDashboardResponse get(int days) {
        if (!ALLOWED_DAYS.contains(days)) {
            throw new AdminException(AdminErrorCode.INVALID_PERIOD);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate to = now.toLocalDate();
        LocalDate from = to.minusDays(days - 1L);
        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = from.minusDays(days);

        Map<LocalDate, Long> signups = metrics.dailySignups(from, to);
        Map<LocalDate, Long> withdrawals = metrics.dailyWithdrawals(from, to);
        Map<LocalDate, Long> quizParticipants = metrics.dailyQuizParticipants(from, to);
        Map<LocalDate, Long> investors = metrics.dailyInvestors(from, to);
        Map<LocalDate, Long> scraps = metrics.dailyScraps(from, to);

        List<DailyPoint> daily = from.datesUntil(to.plusDays(1))
                .map(date -> new DailyPoint(
                        date,
                        signups.getOrDefault(date, 0L),
                        withdrawals.getOrDefault(date, 0L),
                        quizParticipants.getOrDefault(date, 0L),
                        investors.getOrDefault(date, 0L),
                        scraps.getOrDefault(date, 0L)))
                .toList();

        return new UserDashboardResponse(
                from,
                to,
                now,
                metrics.countActiveMembers(),
                new CountMetric(sum(signups), sum(metrics.dailySignups(previousFrom, previousTo))),
                new CountMetric(sum(withdrawals), sum(metrics.dailyWithdrawals(previousFrom, previousTo))),
                rate(metrics.onboarding(from, to), metrics.onboarding(previousFrom, previousTo)),
                // 여러 날 참여한 회원을 한 번만 세야 하므로 일별 값을 더하지 않는다.
                new CountMetric(
                        metrics.distinctQuizParticipants(from, to),
                        metrics.distinctQuizParticipants(previousFrom, previousTo)),
                rate(metrics.quizAccuracy(from, to), metrics.quizAccuracy(previousFrom, previousTo)),
                new CountMetric(
                        metrics.distinctInvestors(from, to), metrics.distinctInvestors(previousFrom, previousTo)),
                new CountMetric(sum(scraps), sum(metrics.dailyScraps(previousFrom, previousTo))),
                daily);
    }

    private static long sum(Map<LocalDate, Long> daily) {
        return daily.values().stream().mapToLong(Long::longValue).sum();
    }

    private static RateMetric rate(Ratio current, Ratio previous) {
        return new RateMetric(current.value(), current.numerator(), current.denominator(), previous.value());
    }
}
