package com.muffin.admin.dashboard.application;

import java.time.LocalDate;
import java.util.Map;

/** 회원 지표 집계. 기간은 {@code from}과 {@code to}를 모두 포함하고, 날짜는 KST 기준이다. */
public interface UserMetricsRepository {

    long countActiveMembers();

    /** 그날 가입한 회원 수. 이후 탈퇴한 회원도 포함한다. */
    Map<LocalDate, Long> dailySignups(LocalDate from, LocalDate to);

    Map<LocalDate, Long> dailyWithdrawals(LocalDate from, LocalDate to);

    /** 그날 퀴즈를 한 문제라도 푼 회원 수. */
    Map<LocalDate, Long> dailyQuizParticipants(LocalDate from, LocalDate to);

    /** 그날 모의투자를 확정한 회원 수. */
    Map<LocalDate, Long> dailyInvestors(LocalDate from, LocalDate to);

    /** 그날 생긴 스크랩 수. 취소한 스크랩은 행이 지워져 빠진다. */
    Map<LocalDate, Long> dailyScraps(LocalDate from, LocalDate to);

    long distinctQuizParticipants(LocalDate from, LocalDate to);

    long distinctInvestors(LocalDate from, LocalDate to);

    /** 기간 안 가입자(탈퇴 제외) 중 온보딩을 마친 회원. */
    Ratio onboarding(LocalDate from, LocalDate to);

    /** 기간 안 제출한 퀴즈 답안 중 정답. */
    Ratio quizAccuracy(LocalDate from, LocalDate to);

    record Ratio(long numerator, long denominator) {

        /** 분모가 0이면 0%가 아니라 "값 없음"이다. */
        public Double value() {
            return denominator == 0 ? null : (double) numerator / denominator;
        }
    }
}
