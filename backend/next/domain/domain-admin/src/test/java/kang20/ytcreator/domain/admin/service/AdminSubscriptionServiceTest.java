package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminTargetFixture;
import kang20.ytcreator.domain.admin.model.AdminSubscription;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionHistory;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionStatus;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionSnapshot;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminSubscriptionServiceTest extends ContextTest {

	private static final Long MISSING = Long.MAX_VALUE;

	private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 13, 0, 0);

	private static final LocalDateTime RENEWED_EXPIRES_AT = LocalDateTime.of(2027, 1, 13, 0, 0);

	private static final LocalDateTime WEBHOOK_AT = LocalDateTime.of(2026, 11, 20, 9, 30);

	@Autowired
	private AdminSubscriptionService subscriptionService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private SubscriptionRepository subscriptionRepository;

	@Autowired
	private SubscriptionHistoryRepository historyRepository;

	@BeforeEach
	void clean() {
		historyRepository.deleteAll();
		subscriptionRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("admin-057")
	@DisplayName("구독 조회는 그 사용자의 구독 계약 상태 · 만료 시각 · 자동 갱신 여부 · 마지막 웹훅 시각을 돌려준다")
	void 구독_계약을_돌려준다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();
		SubscriptionEntity subscription = new SubscriptionEntity(userId, AdminTargetFixture.orderId("sub"), EXPIRES_AT);
		subscription.applyWebhook(SubscriptionStatus.IN_GRACE_PERIOD, RENEWED_EXPIRES_AT, false, WEBHOOK_AT);
		subscriptionRepository.save(subscription);

		AdminSubscriptionStatus status = subscriptionService.find(userId);

		assertThat(status.subscriptions()).singleElement()
			.extracting(AdminSubscription::orderId, AdminSubscription::status, AdminSubscription::expiresAt,
				AdminSubscription::autoRenew, AdminSubscription::lastWebhookOccurredAt)
			.containsExactly(subscription.getOrderId(), SubscriptionStatus.IN_GRACE_PERIOD, RENEWED_EXPIRES_AT,
				false, WEBHOOK_AT);
	}

	@Test
	@Verification("admin-058")
	@DisplayName("구독 상태 변화 이력은 그 사용자의 것만 최근 것부터 나온다")
	void 상태_변화_이력은_그_사용자의_것만_최근_것부터_나온다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();
		Long other = AdminTargetFixture.user(userRepository).getId();
		String orderId = saveSubscription(userId);
		String otherOrderId = saveSubscription(other);
		saveWebhookHistory(orderId, SubscriptionStatus.ACTIVE);
		saveWebhookHistory(otherOrderId, SubscriptionStatus.ACTIVE);
		historyRepository.save(SubscriptionHistoryEntity.recheck(orderId, userId,
			snapshot(SubscriptionStatus.ACTIVE), snapshot(SubscriptionStatus.EXPIRED)));

		List<AdminSubscriptionHistory> histories = subscriptionService.find(userId).histories();

		assertThat(histories).extracting(AdminSubscriptionHistory::orderId, AdminSubscriptionHistory::source,
				AdminSubscriptionHistory::afterStatus)
			.containsExactly(
				tuple(orderId, SubscriptionHistorySource.RECHECK, "EXPIRED"),
				tuple(orderId, SubscriptionHistorySource.WEBHOOK, "ACTIVE"));
	}

	@Test
	@Verification("admin-058")
	@DisplayName("구독 상태 변화 이력은 변화 사유 · 변화 전 상태 · 처리 결과 · 사건 시각을 담는다")
	void 상태_변화_이력은_사유와_결과를_담는다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();
		String orderId = saveSubscription(userId);
		historyRepository.save(SubscriptionHistoryEntity.webhook(orderId, "RENEWED", WEBHOOK_AT,
			snapshot(SubscriptionStatus.ACTIVE), snapshot(SubscriptionStatus.ACTIVE), SubscriptionHistoryResult.APPLIED));

		List<AdminSubscriptionHistory> histories = subscriptionService.find(userId).histories();

		assertThat(histories).singleElement()
			.extracting(AdminSubscriptionHistory::changeReason, AdminSubscriptionHistory::beforeStatus,
				AdminSubscriptionHistory::result, AdminSubscriptionHistory::occurredAt)
			.containsExactly("RENEWED", "ACTIVE", SubscriptionHistoryResult.APPLIED, WEBHOOK_AT);
	}

	@Test
	@Verification("admin-059")
	@DisplayName("구독이 없는 사용자의 구독 조회는 계약도 이력도 비어 있다")
	void 구독이_없으면_비어_있다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();
		saveSubscription(AdminTargetFixture.user(userRepository).getId());

		AdminSubscriptionStatus status = subscriptionService.find(userId);

		assertThat(status.subscriptions()).isEmpty();
		assertThat(status.histories()).isEmpty();
	}

	@Test
	@DisplayName("없는 사용자의 구독을 조회하면 ADMIN_003 이다")
	void 없는_사용자의_구독_조회는_ADMIN_003_이다() {
		ThrowingCallable find = () -> subscriptionService.find(MISSING);

		assertThat(catchThrowable(find)).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.ADMIN_USER_NOT_FOUND));
	}

	private String saveSubscription(Long userId) {
		return subscriptionRepository.save(
			new SubscriptionEntity(userId, AdminTargetFixture.orderId("sub"), EXPIRES_AT)).getOrderId();
	}

	private SubscriptionHistoryEntity saveWebhookHistory(String orderId, SubscriptionStatus after) {
		return historyRepository.save(SubscriptionHistoryEntity.webhook(orderId, "PURCHASED", WEBHOOK_AT, null,
			snapshot(after), SubscriptionHistoryResult.APPLIED));
	}

	private static SubscriptionSnapshot snapshot(SubscriptionStatus status) {
		return new SubscriptionSnapshot(status.name(), EXPIRES_AT, true);
	}
}
