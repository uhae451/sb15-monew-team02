package com.sprint.mission.sb15monewteam02.lounge.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mission.sb15monewteam02.lounge.entity.Keyword;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LoungeRepositoryTest {

  @Autowired
  private KeywordRepository keywordRepository;

  @Autowired
  private LoungeRepository loungeRepository;

  @Autowired
  private EntityManager entityManager;

  @Test
  void 같은_이름의_키워드는_두_번_저장할_수_없다() {
    keywordRepository.saveAndFlush(Keyword.create("AI"));

    assertThatThrownBy(() -> keywordRepository.saveAndFlush(Keyword.create("AI")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void 한_키워드에는_라운지를_하나만_만들_수_있다() {
    Keyword keyword = keywordRepository.saveAndFlush(Keyword.create("AI"));
    loungeRepository.saveAndFlush(Lounge.create(keyword));

    assertThatThrownBy(() -> loungeRepository.saveAndFlush(Lounge.create(keyword)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void 키워드_이름으로_라운지를_찾는다() {
    Keyword ai = keywordRepository.save(Keyword.create("AI"));
    Keyword chip = keywordRepository.save(Keyword.create("반도체"));
    Lounge aiLounge = loungeRepository.save(Lounge.create(ai));
    loungeRepository.save(Lounge.create(chip));
    entityManager.flush();
    entityManager.clear();

    Optional<Lounge> found = loungeRepository.findByKeywordName("AI");
    Optional<Lounge> missing = loungeRepository.findByKeywordName("코스피");

    assertThat(found).get().extracting(Lounge::getId).isEqualTo(aiLounge.getId());
    assertThat(found.get().getName()).isEqualTo("AI");
    assertThat(found.get().getCreatedAt()).isNotNull();
    assertThat(missing).isEmpty();
  }
}
