package com.sprint.mission.sb15monewteam02.interest.listener;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import com.sprint.mission.sb15monewteam02.user.config.PasswordEncoderConfig;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import com.sprint.mission.sb15monewteam02.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// 실제 UserService.hardDelete()가 커밋될 때 리스너가 함께 동작하는지 확인한다.
// 인메모리 H2를 사용하므로 로컬·운영 DB에 접근하지 않는다.
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:subscription-user-deletion;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({SubscriptionService.class, SubscriptionUserEventListener.class, UserService.class, PasswordEncoderConfig.class})
// BEFORE_COMMIT 리스너는 커밋 시점에 실행되므로, 테스트 트랜잭션(롤백)으로 감싸지 않는다
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SubscriptionUserDeletionIntegrationTest {

    @Autowired private SubscriptionService subscriptionService;
    @Autowired private UserService userService;
    @Autowired private InterestRepository interestRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private UserRepository userRepository;

    @Test
    void 사용자를_물리_삭제하면_구독이_삭제되고_구독자_수가_줄어든다() {
        // given
        UUID ai = interestRepository.save(Interest.create("인공지능", List.of("AI"))).getId();
        UUID economy = interestRepository.save(Interest.create("경제", List.of("주식"))).getId();
        UUID leaving = saveUser("leaving");
        UUID staying = saveUser("staying");

        subscriptionService.subscribe(ai, leaving);
        subscriptionService.subscribe(economy, leaving);
        subscriptionService.subscribe(ai, staying);

        // when
        userService.hardDelete(leaving);

        // then
        assertThat(subscriberCount(ai)).isEqualTo(1);
        assertThat(subscriberCount(economy)).isZero();
        assertThat(subscriptionRepository.findAllSubscribedInterestIds(leaving)).isEmpty();
        assertThat(subscriptionRepository.findAllSubscribedInterestIds(staying)).containsExactly(ai);
    }

    private UUID saveUser(String name) {
        return userRepository.save(new User(name + "@example.com", name, "password")).getId();
    }

    private long subscriberCount(UUID interestId) {
        return interestRepository.findById(interestId).orElseThrow().getSubscriberCount();
    }
}
