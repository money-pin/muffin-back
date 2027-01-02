package com.muffin.admin.dashboard.presentation.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 회원 지표. 기간은 오늘을 포함하고 모든 날짜는 KST 기준이다.
 *
 * @param daily 기간의 모든 날짜. 데이터가 없는 날은 0
 */
public record UserDashboardResponse(
        LocalDate from,
        LocalDate to,
        LocalDateTime generatedAt,
        long activeMembers,
        CountMetric signups,
        CountMetric withdrawals,
        RateMetric onboarding,
        CountMetric quizParticipants,
        RateMetric quizAccuracy,
        CountMetric investors,
        CountMetric scraps,
        List<DailyPoint> daily) {

    /** @param previous 바로 앞 같은 길이 기간의 값 */
    public record CountMetric(long current, long previous) {}

    /**
     * @param current 비율(0~1). 분모가 0이면 null
     * @param previous 바로 앞 같은 길이 기간의 비율. 분모가 0이면 null
     */
    public record RateMetric(Double current, long numerator, long denominator, Double previous) {}

    public record DailyPoint(
            LocalDate date, long signups, long withdrawals, long quizParticipants, long investors, long scraps) {}
}
