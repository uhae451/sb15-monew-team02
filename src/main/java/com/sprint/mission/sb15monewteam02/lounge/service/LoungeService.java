package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.entity.Keyword;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.repository.KeywordRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungeRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class LoungeService {

  private final KeywordRepository keywordRepository;
  private final LoungeRepository loungeRepository;
  private final ArticleKeywordService articleKeywordService;

  // 키워드마다 라운지를 연다. 이미 있는 키워드는 그 라운지를 그대로 쓴다.
  public List<Lounge> openLounges(Collection<String> keywords) {
    Set<String> names = new LinkedHashSet<>();
    keywords.stream().map(Keyword::normalize).filter(Objects::nonNull).forEach(names::add);

    List<Lounge> lounges = new ArrayList<>();
    for (String name : names) {
      lounges.add(loungeRepository.findByKeywordName(name).orElseGet(() -> openNewLounge(name)));
    }
    return lounges;
  }

  private Lounge openNewLounge(String name) {
    Keyword keyword = keywordRepository.findByName(name)
        .orElseGet(() -> createKeyword(name));
    return loungeRepository.save(Lounge.create(keyword));
  }

  // 처음 등록된 키워드는 최근 7일 기사를 붙인다.
  private Keyword createKeyword(String name) {
    Keyword keyword = keywordRepository.save(Keyword.create(name));
    articleKeywordService.backfill(keyword, Instant.now());
    return keyword;
  }
}
