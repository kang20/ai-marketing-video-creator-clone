package kang20.ytcreator.domain.subscription.service;

import static kang20.ytcreator.domain.subscription.SubscriptionFixture.AUTH_HEADER;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.snapshot;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.statusChanged;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.ACTIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.subscription.SubscriptionFixture;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
public abstract class SubscriptionServiceTestSupport extends ContextTest {

	protected static final LocalDateTime FIRST = LocalDateTime.of(2026, 9, 1, 0, 0);

	protected static final LocalDateTime LATER_EXPIRY = LocalDateTime.of(2026, 12, 1, 0, 0);

	@Autowired
	protected SubscriptionService subscriptionService;

	@Autowired
	protected SubscriptionStatusService subscriptionStatusService;

	@Autowired
	protected SubscriptionRepository subscriptionRepository;

	@Autowired
	protected SubscriptionHistoryRepository subscriptionHistoryRepository;

	protected UserContext user;

	protected String order;

	@BeforeEach
	void cleanSubscriptions() {
		subscriptionRepository.deleteAll();
		subscriptionHistoryRepository.deleteAll();
		user = new UserContext(SubscriptionFixture.newUserId());
		order = SubscriptionFixture.orderId("primary");
	}

	protected void receive(SubscriptionWebhook webhook) {
		subscriptionStatusService.handleWebhook(AUTH_HEADER, webhook);
	}

	protected LocalDateTime staleSubscription(LocalDateTime webhookAt) {
		subscriptionService.grant(user.userId(), order);
		LocalDateTime pastExpiry = LocalDateTime.now().minusDays(10).withNano(0);
		receive(statusChanged(order, webhookAt, null, snapshot(ACTIVE, pastExpiry, true)));
		return pastExpiry;
	}

	protected SubscriptionEntity rowOf(String orderId) {
		return subscriptionRepository.findByOrderId(orderId).orElseThrow();
	}

	protected List<SubscriptionHistoryEntity> historiesOf(String orderId) {
		return subscriptionHistoryRepository.findAllByOrderIdOrderByIdAsc(orderId);
	}

	protected List<SubscriptionHistoryEntity> recheckHistoriesOf(String orderId) {
		return historiesOf(orderId).stream()
			.filter(history -> history.getSource() == SubscriptionHistorySource.RECHECK)
			.toList();
	}

	protected void assertRow(SubscriptionStatus status, LocalDateTime expiresAt, LocalDateTime lastWebhookAt) {
		assertThat(rowOf(order))
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(status, expiresAt, lastWebhookAt);
	}

	protected static void assertRejected(ThrowingCallable call, ErrorType expected) {
		assertThatThrownBy(call)
			.isInstanceOf(CoreException.class)
			.extracting(thrown -> ((CoreException) thrown).getErrorType())
			.isEqualTo(expected);
	}

	protected static void failQuietly(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(RuntimeException.class);
	}
}
