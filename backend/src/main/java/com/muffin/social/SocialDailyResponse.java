package com.muffin.social;

import java.time.LocalDate;
import java.util.List;

/** 게시물 재료. 상승/하락 방향은 앱에서 확인하는 '정답'이라 담지 않는다. */
public record SocialDailyResponse(LocalDate date, String headline, List<Item> news) {

    public record Item(Long newsId, String title, String summary, String sectorCode, Long viewCount) {}
}
