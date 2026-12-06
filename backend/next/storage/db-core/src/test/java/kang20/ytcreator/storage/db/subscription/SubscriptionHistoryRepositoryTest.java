package kang20.ytcreator.storage.db.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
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
class SubscriptionHistoryRepositoryTest {

	private static final String ORDER_ID = "13c9a1ff-6f0e-4a2b-9f10-5c7a1e2d3b4c";

	private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 10, 6, 0, 0);

	private static final SubscriptionSnapshot AFTER = new SubscriptionSnapshot("ACTIVE", EXPIRES_AT, true);

	@Autowired
	private SubscriptionHistoryRepository repository;

	@Autowired
	private EntityManager entityManager;

	@Test
	@Verification("subscription-025")
	@DisplayName("주문의 구독 이력을 쌓인 순서대로 찾는다 — 다른 주문의 이력은 섞이지 않는다")
	void 주문의_이력을_순서대로_찾는다() {
		save(ORDER_ID, "CREATED");
		save("other-order", "RENEWED");
		save(ORDER_ID, "RENEWED");

		List<SubscriptionHistoryEntity> histories = repository.findAllByOrderIdOrderByIdAsc(ORDER_ID);

		assertThat(histories).extracting(SubscriptionHistoryEntity::getChangeReason)
			.containsExactly("CREATED", "RENEWED");
	}

	@Test
	@Verification("subscription-025")
	@DisplayName("같은 주문의 같은 웹훅도 받은 만큼 이력이 쌓인다")
	void 같은_웹훅도_받은_만큼_쌓인다() {
		save(ORDER_ID, "RENEWED");

		save(ORDER_ID, "RENEWED");

		assertThat(repository.findAllByOrderIdOrderByIdAsc(ORDER_ID)).hasSize(2);
	}

	@Test
	@Verification("subscription-023")
	@DisplayName("변경 전후 상태를 저장한 값 그대로 다시 읽는다")
	void 변경_전후_상태를_그대로_읽는다() {
		SubscriptionSnapshot before = new SubscriptionSnapshot("ON_HOLD", null, false);
		Long id = repository.saveAndFlush(SubscriptionHistoryEntity.webhook(ORDER_ID, "RECOVERED", null, before,
			AFTER, SubscriptionHistoryResult.APPLIED)).getId();
		entityManager.clear();

		SubscriptionHistoryEntity found = repository.findById(id).orElseThrow();

		assertThat(List.of(found.getBefore().getStatus(), found.getBefore().getAutoRenew(),
			found.getAfter().getStatus(), found.getAfter().getExpiresAt(), found.getAfter().getAutoRenew()))
			.containsExactly("ON_HOLD", false, "ACTIVE", EXPIRES_AT, true);
	}

	@Test
	@Verification("subscription-026")
	@DisplayName("변경 전 상태가 없는 웹훅 이력은 변경 전 상태를 비워서 읽는다")
	void 변경_전_상태가_없으면_비어서_읽는다() {
		Long id = save(ORDER_ID, "CREATED").getId();
		entityManager.clear();

		SubscriptionHistoryEntity found = repository.findById(id).orElseThrow();

		assertThat(found.getBefore()).isNull();
	}

	@Test
	@Verification("subscription-023")
	@DisplayName("받은 시각은 생성 시각이다")
	void 받은_시각은_생성_시각이다() {
		SubscriptionHistoryEntity saved = save(ORDER_ID, "RENEWED");

		assertThat(saved.getCreatedAt()).isNotNull();
	}

	@Test
	@Verification("subscription-031")
	@DisplayName("변경 사유가 열 크기를 넘으면 이력을 저장하지 못한다")
	void 변경_사유가_열_크기를_넘으면_실패한다() {
		ThrowingCallable save = () -> save(ORDER_ID, "R".repeat(41));

		assertThatThrownBy(save).isInstanceOf(DataIntegrityViolationException.class);
	}

	private SubscriptionHistoryEntity save(String orderId, String changeReason) {
		return repository.saveAndFlush(SubscriptionHistoryEntity.webhook(orderId, changeReason,
			LocalDateTime.of(2026, 9, 1, 0, 0), null, AFTER, SubscriptionHistoryResult.APPLIED));
	}
}
