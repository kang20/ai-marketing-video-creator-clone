package kang20.ytcreator.storage.db.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@Tag("context")
@DataJpaTest
class SubscriptionRepositoryTest {

	private static final Long USER_ID = 9401L;

	private static final Long OTHER_USER_ID = 9402L;

	private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 9, 14, 12, 0);

	@Autowired
	private SubscriptionRepository repository;

	@Test
	@DisplayName("구독은 주문 식별자로 찾는다")
	void 주문_식별자로_찾는다() {
		repository.saveAndFlush(new SubscriptionEntity(USER_ID, "order-find", EXPIRES_AT));

		Optional<SubscriptionEntity> found = repository.findByOrderId("order-find");

		assertThat(found).hasValueSatisfying(row -> assertThat(row)
			.extracting(SubscriptionEntity::getUserId, SubscriptionEntity::getSubscriptionStatus)
			.containsExactly(USER_ID, SubscriptionStatus.ACTIVE));
	}

	@Test
	@Verification("subscription-004")
	@DisplayName("같은 주문으로 계약이 두 번 저장되지 않는다")
	void 같은_주문은_한_번만_저장된다() {
		repository.saveAndFlush(new SubscriptionEntity(USER_ID, "order-twice", EXPIRES_AT));

		ThrowingCallable duplicate = () -> repository.saveAndFlush(
			new SubscriptionEntity(OTHER_USER_ID, "order-twice", EXPIRES_AT));

		assertThatThrownBy(duplicate).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("subscription-052")
	@DisplayName("사용자의 가장 최근 계약은 가장 나중에 열린 계약이다")
	void 가장_최근_계약은_나중에_열린_계약이다() {
		repository.saveAndFlush(new SubscriptionEntity(USER_ID, "order-older", EXPIRES_AT.plusDays(60)));
		repository.saveAndFlush(new SubscriptionEntity(USER_ID, "order-newer", EXPIRES_AT));

		Optional<SubscriptionEntity> latest = repository.findFirstByUserIdOrderByIdDesc(USER_ID);

		assertThat(latest).map(SubscriptionEntity::getOrderId).contains("order-newer");
	}

	@Test
	@DisplayName("구독 상태는 저장 뒤에도 남는다")
	void 구독_상태가_저장된다() {
		SubscriptionEntity subscription = repository.saveAndFlush(
			new SubscriptionEntity(USER_ID, "order-status", EXPIRES_AT));
		subscription.applyWebhook(SubscriptionStatus.IN_GRACE_PERIOD, null, null, EXPIRES_AT);
		repository.saveAndFlush(subscription);

		Optional<SubscriptionEntity> found = repository.findByOrderId("order-status");

		assertThat(found).map(SubscriptionEntity::getSubscriptionStatus).contains(SubscriptionStatus.IN_GRACE_PERIOD);
	}
}
