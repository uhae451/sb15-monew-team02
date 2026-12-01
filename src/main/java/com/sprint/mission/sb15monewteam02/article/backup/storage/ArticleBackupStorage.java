package com.sprint.mission.sb15monewteam02.article.backup.storage;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import java.time.LocalDate;
import java.util.List;

public interface ArticleBackupStorage {

  void save(LocalDate date, List<ArticleBackupDto> articles);

  List<ArticleBackupDto> load(LocalDate date);

  boolean exists(LocalDate date);
}