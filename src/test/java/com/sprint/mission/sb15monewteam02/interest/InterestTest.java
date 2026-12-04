package com.sprint.mission.sb15monewteam02.interest;

import com.sprint.mission.sb15monewteam02.common.exception.InterestForbiddenException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestKeywordEmptyException;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


class InterestTest {

    List<String> input;
    Interest interest;
    @BeforeEach
    void setup(){
         input = new ArrayList<>(List.of("AI"));
        interest = Interest.create("인공지능", input);
    }


    @Test
    void 생성_이후_전달받은_리스트를_바꿔도_키워드는_변하지_않는다() {

        // when
        input.add("머신러닝");
        // then
        assertThat(interest.getKeywords()).containsExactly("AI");
    }

    @Test
    void 조회한_키워드_목록을_외부에서_수정할_수_없다() {

        // when&then
        assertThatThrownBy(() -> interest.getKeywords().add("머신러닝"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void 잘못된_키워드로_수정해도_기존_키워드는_유지된다() {

        // when
        assertThatThrownBy(() -> interest.updateKeywords(List.of()))
                .isInstanceOf(InterestKeywordEmptyException.class);

        // then
        assertThat(interest.getKeywords()).containsExactly("AI");
    }

    @Test
    void 생성_직후_구독자_수는_0이다() {

        // when&then
        assertThat(interest.getSubscriberCount()).isZero();
    }

    @Test
    void 등록한_본인은_수정_삭제_권한_검증을_통과한다() {

        // given
        UUID ownerId = UUID.randomUUID();
        Interest owned = Interest.create("경제", List.of("주식"), ownerId);

        // when & then
        assertThatCode(() -> owned.validateModifiableBy(ownerId))
                .doesNotThrowAnyException();
    }

    @Test
    void 다른_사용자는_수정_삭제_권한_검증에_실패한다() {

        // given
        Interest owned = Interest.create("경제", List.of("주식"), UUID.randomUUID());

        // when & then
        assertThatThrownBy(() -> owned.validateModifiableBy(UUID.randomUUID()))
                .isInstanceOf(InterestForbiddenException.class);
    }

    @Test
    void 등록자가_없는_관심사는_누구나_수정_삭제할_수_있다() {

        // given: 등록자 없이 만든 관심사
        // when & then
        assertThatCode(() -> interest.validateModifiableBy(UUID.randomUUID()))
                .doesNotThrowAnyException();
    }

    @Test
    void 요청자_id가_없으면_수정_삭제할_수_없다() {

        // given
        Interest owned = Interest.create("경제", List.of("주식"), UUID.randomUUID());

        // when & then
        assertThatThrownBy(() -> owned.validateModifiableBy(null))
                .isInstanceOf(InterestForbiddenException.class);
    }
}
