package com.muffin.social;

import com.muffin.briefing.application.query.BriefingQueryService;
import com.muffin.briefing.domain.enums.BriefingStatus;
import com.muffin.briefing.presentation.dto.BriefingResponse;
import com.muffin.news.domain.news.News;
import com.muffin.news.domain.sectorimpact.enums.ImpactType;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SocialDailyQueryService {

    private static final int NEWS_COUNT = 3;

    private final BriefingQueryService briefingQueryService;
    private final EntityManager entityManager;
    private final Clock clock;

    @Transactional(readOnly = true)
    public SocialDailyResponse getDaily() {
        LocalDate today = LocalDate.now(clock);
        BriefingResponse briefing = briefingQueryService.getTodayBriefing();
        String headline =
                briefing.status() == BriefingStatus.PUBLISHED && briefing.isToday() ? briefing.headline() : null;

        // 앱의 오늘의 브리핑에 담긴 뉴스를 같은 순서로 쓴다. 오늘 발행분이 없으면 비운다.
        List<SocialDailyResponse.Item> items = new ArrayList<>();
        if (headline != null) {
            for (BriefingResponse.Issue issue :
                    briefing.issues().stream().limit(NEWS_COUNT).toList()) {
                items.add(toItem(issue));
            }
        }
        return new SocialDailyResponse(today, headline, items);
    }

    private SocialDailyResponse.Item toItem(BriefingResponse.Issue issue) {
        News news = entityManager.find(News.class, issue.newsId());
        // 영향이 큰 섹터를 먼저, 같으면 앱 노출 순서대로 고른다. 중립뿐이면 중립 섹터라도 쓴다.
        List<String> sector = entityManager
                .createQuery(
                        """
                        SELECT s.sectorCode FROM NewsSectorImpact i, Sector s
                        WHERE i.sectorId = s.id AND i.newsId = :newsId AND s.isActive = true
                        ORDER BY CASE WHEN i.impact IN (:strong) THEN 0 WHEN i.impact = :neutral THEN 2 ELSE 1 END,
                                 s.sectorOrder, s.id
                        """,
                        String.class)
                .setParameter("newsId", issue.newsId())
                .setParameter("neutral", ImpactType.NEUTRAL)
                .setParameter("strong", List.of(ImpactType.STRONG_POSITIVE, ImpactType.STRONG_NEGATIVE))
                .setMaxResults(1)
                .getResultList();
        // 원 기사가 없으면 브리핑에 적힌 제목과 요약을 쓴다.
        return new SocialDailyResponse.Item(
                issue.newsId(),
                news != null ? news.getTitle() : issue.title(),
                news != null ? news.getSummary() : issue.summary(),
                sector.isEmpty() ? null : sector.get(0),
                news != null ? news.getViewCount() : null);
    }
}
