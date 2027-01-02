package com.muffin.admin.dashboard.infrastructure;

import com.muffin.admin.dashboard.application.UserMetricsRepository;
import com.muffin.investment.domain.investment.QInvestment;
import com.muffin.investment.domain.investment.enums.InvestmentStatus;
import com.muffin.quiz.domain.quizsession.QQuizAttempt;
import com.muffin.quiz.domain.quizsession.QQuizSession;
import com.muffin.scrap.domain.QScrap;
import com.muffin.user.domain.QUser;
import com.muffin.user.domain.enums.UserStatus;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserMetricsRepositoryImpl implements UserMetricsRepository {

    private static final QUser user = QUser.user;
    private static final QQuizSession quizSession = QQuizSession.quizSession;
    private static final QQuizAttempt quizAttempt = QQuizAttempt.quizAttempt;
    private static final QInvestment investment = QInvestment.investment;
    private static final QScrap scrap = QScrap.scrap;

    private final JPAQueryFactory queryFactory;

    @Override
    public long countActiveMembers() {
        return count(user, user.userId.count(), user.status.eq(UserStatus.ACTIVE));
    }

    @Override
    public Map<LocalDate, Long> dailySignups(LocalDate from, LocalDate to) {
        return daily(user, dateOf(user.createdAt), user.userId.count(), within(user.createdAt, from, to));
    }

    @Override
    public Map<LocalDate, Long> dailyWithdrawals(LocalDate from, LocalDate to) {
        return daily(user, dateOf(user.deletedAt), user.userId.count(), within(user.deletedAt, from, to));
    }

    @Override
    public Map<LocalDate, Long> dailyQuizParticipants(LocalDate from, LocalDate to) {
        return daily(
                quizSession, quizSession.date, quizSession.userId.countDistinct(), quizSession.date.between(from, to));
    }

    @Override
    public Map<LocalDate, Long> dailyInvestors(LocalDate from, LocalDate to) {
        return daily(investment, investment.investDate, investment.userId.countDistinct(), confirmedWithin(from, to));
    }

    @Override
    public Map<LocalDate, Long> dailyScraps(LocalDate from, LocalDate to) {
        return daily(scrap, dateOf(scrap.createdAt), scrap.id.count(), within(scrap.createdAt, from, to));
    }

    @Override
    public long distinctQuizParticipants(LocalDate from, LocalDate to) {
        return count(quizSession, quizSession.userId.countDistinct(), quizSession.date.between(from, to));
    }

    @Override
    public long distinctInvestors(LocalDate from, LocalDate to) {
        return count(investment, investment.userId.countDistinct(), confirmedWithin(from, to));
    }

    @Override
    public Ratio onboarding(LocalDate from, LocalDate to) {
        BooleanExpression joined = within(user.createdAt, from, to).and(user.status.ne(UserStatus.WITHDRAWN));
        return new Ratio(
                count(user, user.userId.count(), joined.and(user.onboardingCompleted.isTrue())),
                count(user, user.userId.count(), joined));
    }

    @Override
    public Ratio quizAccuracy(LocalDate from, LocalDate to) {
        // 참여자 수와 날짜 기준을 맞추려고 제출 시각이 아니라 퀴즈 날짜로 거른다.
        BooleanExpression answered = quizAttempt.quizSession.date.between(from, to);
        return new Ratio(
                count(quizAttempt, quizAttempt.id.count(), answered.and(quizAttempt.correct.isTrue())),
                count(quizAttempt, quizAttempt.id.count(), answered));
    }

    private Map<LocalDate, Long> daily(
            EntityPath<?> from, Expression<LocalDate> date, NumberExpression<Long> count, Predicate condition) {
        Map<LocalDate, Long> result = new HashMap<>();
        for (Tuple row : queryFactory
                .select(date, count)
                .from(from)
                .where(condition)
                .groupBy(date)
                .fetch()) {
            result.put(row.get(date), row.get(count));
        }
        return result;
    }

    private long count(EntityPath<?> from, NumberExpression<Long> count, Predicate condition) {
        Long result = queryFactory.select(count).from(from).where(condition).fetchOne();
        return result == null ? 0L : result;
    }

    private static BooleanExpression confirmedWithin(LocalDate from, LocalDate to) {
        return investment.investDate.between(from, to).and(investment.status.eq(InvestmentStatus.CONFIRMED));
    }

    private static BooleanExpression within(DateTimePath<LocalDateTime> path, LocalDate from, LocalDate to) {
        return path.goe(from.atStartOfDay()).and(path.lt(to.plusDays(1).atStartOfDay()));
    }

    private static Expression<LocalDate> dateOf(DateTimePath<LocalDateTime> path) {
        return Expressions.dateTemplate(LocalDate.class, "cast({0} as LocalDate)", path);
    }
}
