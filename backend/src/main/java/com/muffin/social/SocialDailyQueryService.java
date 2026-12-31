package com.muffin.social;

import com.muffin.briefing.application.query.BriefingQueryService;
import com.muffin.briefing.domain.enums.BriefingStatus;
import com.muffin.briefing.presentation.dto.BriefingResponse;
import com.muffin.news.domain.news.enums.NewsStatus;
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

        // 아침 수집분에는 전날 작성된 기사가 섞여 있어 전날 0시부터 본다.
        List<Object[]> candidates = entityManager
                .createQuery(
                        """
                        SELECT n.id, n.title, n.viewCount, n.summary FROM News n
                        WHERE n.status = :status AND n.deletedAt IS NULL AND n.publishedAt >= :since
                        ORDER BY n.viewCount DESC, n.publishedAt DESC
                        """,
                        Object[].class)
                .setParameter("status", NewsStatus.PUBLISHED)
                .setParameter("since", today.minusDays(1).atStartOfDay())
                .setMaxResults(30)
                .getResultList();

        List<SocialDailyResponse.Item> items = new ArrayList<>();
        for (Object[] row : candidates) {
            // 영향이 큰 섹터를 먼저, 같으면 앱 노출 순서대로 고른다. 영향 섹터가 없는 기사는 건너뛴다.
            List<String> sector = entityManager
                    .createQuery(
                            """
                            SELECT s.sectorCode FROM NewsSectorImpact i, Sector s
                            WHERE i.sectorId = s.id AND i.newsId = :newsId
                              AND i.impact <> :neutral AND s.isActive = true
                            ORDER BY CASE WHEN i.impact IN (:strong) THEN 0 ELSE 1 END, s.sectorOrder, s.id
                            """,
                            String.class)
                    .setParameter("newsId", row[0])
                    .setParameter("neutral", ImpactType.NEUTRAL)
                    .setParameter("strong", List.of(ImpactType.STRONG_POSITIVE, ImpactType.STRONG_NEGATIVE))
                    .setMaxResults(1)
                    .getResultList();
            if (!sector.isEmpty()) {
                items.add(new SocialDailyResponse.Item(
                        (Long) row[0], (String) row[1], (String) row[3], sector.get(0), (Long) row[2]));
            }
            if (items.size() == NEWS_COUNT) {
                break;
            }
        }
        return new SocialDailyResponse(today, headline, items);
    }
}
