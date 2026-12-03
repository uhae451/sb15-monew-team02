package com.sprint.mission.sb15monewteam02.article.collection.config;

import java.util.Map;

public final class NewsRssSources {

  private NewsRssSources() {
  }

  // 자동 수집과 수동 수집에서 공통으로 사용하는 RSS 수집 대상
  public static final Map<String, String> RSS_SOURCES = Map.of(
      "한국경제", "https://www.hankyung.com/feed/all-news",
      "조선일보", "https://www.chosun.com/arc/outboundfeeds/rss/?outputType=xml",
      "연합뉴스", "https://www.yonhapnewstv.co.kr/browse/feed/"
  );
}