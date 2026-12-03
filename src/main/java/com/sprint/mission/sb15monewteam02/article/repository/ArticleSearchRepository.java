package com.sprint.mission.sb15monewteam02.article.repository;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleSearchRequest;
import com.sprint.mission.sb15monewteam02.article.dto.ArticleSlice;
import java.util.UUID;

public interface ArticleSearchRepository {

  ArticleSlice search(ArticleSearchRequest request);

  ArticleSlice search(ArticleSearchRequest request, UUID userId);
}