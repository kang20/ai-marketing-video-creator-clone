package kang20.ytcreator.storage.db.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SubscriptionEntityTest {

	private static final Long USER_ID = 7001L;

	private static final String ORDER_ID = "sub-fixture-order";

	private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 9, 14, 12, 0);

	private static final LocalDateTime BASE = LocalDateTime.of(2026, 9, 1, 0, 0);

	@Test
	@Verification("subscription-001")
	@DisplayName("start — 활성·추정 만료·자동 갱신·웹훅 미수신으로 태어난다")
	void 개시() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);

		assertThat(subscription)
			.extracting(SubscriptionEntity::getUserId, SubscriptionEntity::getOrderId,
				SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::isAutoRenew, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(USER_ID, ORDER_ID, SubscriptionStatus.ACTIVE, EXPIRES_AT, true, null);
	}

	@Test
	@DisplayName("사용자 · 주문 식별자 · 추정 만료가 비면 구독을 열지 못한다")
	void 필수값이_비면_열지_못한다() {
		ThrowingCallable noOrder = () -> new SubscriptionEntity(USER_ID, null, EXPIRES_AT);

		assertThatThrownBy(noOrder).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("subscription-040")
	@DisplayName("applyClientSnapshot — 상태·만료·자동 갱신만 바꾸고 웹훅 기준값은 손대지 않는다")
	void 클라이언트_스냅샷_반영() {
		SubscriptionEntity subscription = webhookAppliedAt(BASE);
		LocalDateTime corrected = LocalDateTime.of(2026, 10, 1, 0, 0);

		subscription.applyClientSnapshot(SubscriptionStatus.PAUSED, corrected, false);

		assertThat(subscription)
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::isAutoRenew, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(SubscriptionStatus.PAUSED, corrected, false, BASE);
	}

	@Test
	@Verification("subscription-039")
	@DisplayName("applyClientSnapshot — expiresAt 이 null 이면 기존 만료를 유지한다")
	void 클라이언트_만료가_비면_유지() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);

		subscription.applyClientSnapshot(SubscriptionStatus.ON_HOLD, null, true);

		assertThat(subscription.getExpiresAt()).isEqualTo(EXPIRES_AT);
	}

	@Test
	@Verification("subscription-015")
	@DisplayName("applyWebhook — 첫 웹훅은 기준값이 없어 발생 시각과 무관하게 반영된다")
	void 첫_웹훅은_무조건_반영() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);
		LocalDateTime longAgo = LocalDateTime.of(2020, 1, 1, 0, 0);
		LocalDateTime newExpiry = LocalDateTime.of(2026, 12, 1, 0, 0);

		boolean applied = subscription.applyWebhook(SubscriptionStatus.PAUSED, newExpiry, false, longAgo);

		assertThat(applied).isTrue();
		assertThat(subscription)
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::isAutoRenew, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(SubscriptionStatus.PAUSED, newExpiry, false, longAgo);
	}

	@Test
	@Verification("subscription-016")
	@DisplayName("applyWebhook — 기준값과 같거나 그보다 과거인 웹훅은 아무것도 바꾸지 않는다")
	void 같은_시각의_웹훅은_반영하지_않는다() {
		SubscriptionEntity subscription = webhookAppliedAt(BASE);

		boolean applied = subscription.applyWebhook(SubscriptionStatus.PAUSED, LocalDateTime.of(2020, 1, 1, 0, 0),
			false, BASE);

		assertThat(applied).isFalse();
		assertUnchanged(subscription);
	}

	@Test
	@Verification("subscription-016")
	@DisplayName("기준값보다 이른 웹훅은 아무것도 바꾸지 않는다")
	void 이른_웹훅은_반영하지_않는다() {
		SubscriptionEntity subscription = webhookAppliedAt(BASE);

		boolean applied = subscription.applyWebhook(SubscriptionStatus.PAUSED, LocalDateTime.of(2020, 1, 1, 0, 0),
			false, BASE.minusSeconds(1));

		assertThat(applied).isFalse();
		assertUnchanged(subscription);
	}

	@Test
	@Verification("subscription-014")
	@DisplayName("기준값보다 늦은 웹훅은 반영하고 기준값을 그 발생 시각으로 옮긴다")
	void 늦은_웹훅은_반영한다() {
		SubscriptionEntity subscription = webhookAppliedAt(BASE);

		boolean applied = subscription.applyWebhook(SubscriptionStatus.PAUSED, EXPIRES_AT, true, BASE.plusSeconds(1));

		assertThat(applied).isTrue();
		assertThat(subscription.getLastWebhookOccurredAt()).isEqualTo(BASE.plusSeconds(1));
	}

	@Test
	@Verification("subscription-017")
	@DisplayName("applyWebhook — expiresAt·autoRenew 가 null 이면 기존 값을 유지한다")
	void 비어_온_값은_기존_값을_유지() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);
		subscription.applyWebhook(SubscriptionStatus.ACTIVE, EXPIRES_AT, false, BASE);

		subscription.applyWebhook(SubscriptionStatus.PAUSED, null, null, BASE.plusDays(1));

		assertThat(subscription)
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::isAutoRenew)
			.containsExactly(SubscriptionStatus.PAUSED, EXPIRES_AT, false);
	}

	@Test
	@Verification("subscription-018")
	@DisplayName("applyWebhook — occurredAt 이 null 이면 반영하되 순서 기준값은 그대로다")
	void 발생시각이_비면_기준값_유지() {
		SubscriptionEntity subscription = webhookAppliedAt(BASE);

		boolean applied = subscription.applyWebhook(SubscriptionStatus.PAUSED, EXPIRES_AT, true, null);

		assertThat(applied).isTrue();
		assertThat(subscription)
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(SubscriptionStatus.PAUSED, BASE);
	}

	@Test
	@Verification("subscription-019")
	@DisplayName("hasMissedWebhook — 직전 상태가 우리 상태와 다르면 유실이다")
	void 직전_상태가_다르면_유실이다() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);

		boolean missed = subscription.hasMissedWebhook("ON_HOLD");

		assertThat(missed).isTrue();
	}

	@Test
	@Verification("subscription-019")
	@DisplayName("직전 상태가 우리 상태와 같으면 유실이 아니다")
	void 직전_상태가_같으면_유실이_아니다() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);

		boolean missed = subscription.hasMissedWebhook("ACTIVE");

		assertThat(missed).isFalse();
	}

	@Test
	@Verification("subscription-019")
	@DisplayName("hasMissedWebhook — 직전 상태가 없으면 유실이 아니다")
	void 직전_상태가_없으면_유실이_아니다() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);

		boolean missed = subscription.hasMissedWebhook(null);

		assertThat(missed).isFalse();
	}

	@Test
	@Verification("subscription-019")
	@DisplayName("hasMissedWebhook — 모르는 상태 어휘가 와도 터지지 않고 유실로 읽는다")
	void 모르는_어휘는_유실로_읽는다() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);

		boolean missed = subscription.hasMissedWebhook("TOSS_INVENTED_THIS");

		assertThat(missed).isTrue();
	}

	@Test
	@Verification("subscription-028")
	@DisplayName("snapshot — 지금의 구독 상태 · 만료 · 자동 갱신 여부를 담는다")
	void 지금_값을_담는다() {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);
		subscription.applyClientSnapshot(SubscriptionStatus.PAUSED, null, false);

		SubscriptionSnapshot snapshot = subscription.snapshot();

		assertThat(snapshot)
			.extracting(SubscriptionSnapshot::getStatus, SubscriptionSnapshot::getExpiresAt,
				SubscriptionSnapshot::getAutoRenew)
			.containsExactly("PAUSED", EXPIRES_AT, false);
	}

	private static SubscriptionEntity webhookAppliedAt(LocalDateTime occurredAt) {
		SubscriptionEntity subscription = new SubscriptionEntity(USER_ID, ORDER_ID, EXPIRES_AT);
		subscription.applyWebhook(SubscriptionStatus.ACTIVE, EXPIRES_AT, true, occurredAt);
		return subscription;
	}

	private static void assertUnchanged(SubscriptionEntity subscription) {
		assertThat(subscription)
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::isAutoRenew, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(SubscriptionStatus.ACTIVE, EXPIRES_AT, true, BASE);
	}
}
