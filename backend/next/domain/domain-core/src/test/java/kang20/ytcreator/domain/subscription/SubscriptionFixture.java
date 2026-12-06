package kang20.ytcreator.domain.subscription;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import kang20.ytcreator.domain.subscription.model.SubscriptionRecheck;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;

public final class SubscriptionFixture {

	public static final String SECRET = "test-webhook-shared-secret";

	public static final String AUTH_HEADER = "Basic " + SECRET;

	private static final AtomicLong USER_SEQ = new AtomicLong(5000L);

	private static final AtomicInteger ORDER_SEQ = new AtomicInteger();

	private SubscriptionFixture() {
	}

	public static Long newUserId() {
		return USER_SEQ.incrementAndGet();
	}

	public static String orderId(String label) {
		return "sub-" + label + "-" + ORDER_SEQ.incrementAndGet();
	}

	public static SubscriptionEntity open(SubscriptionRepository repository, Long userId, String orderId,
			LocalDateTime expiresAt) {
		return repository.save(new SubscriptionEntity(userId, orderId, expiresAt));
	}

	public static SubscriptionEntity openWith(SubscriptionRepository repository, Long userId, String orderId,
			SubscriptionStatus status, LocalDateTime expiresAt) {
		SubscriptionEntity subscription = new SubscriptionEntity(userId, orderId, expiresAt);
		subscription.applyClientSnapshot(status, expiresAt, true);
		return repository.save(subscription);
	}

	public static SubscriptionWebhook statusChanged(String orderId, LocalDateTime occurredAt,
			SubscriptionWebhook.Snapshot previous, SubscriptionWebhook.Snapshot current) {
		return new SubscriptionWebhook("subscription.status_changed", occurredAt, orderId, "RENEWED", previous, current);
	}

	public static SubscriptionWebhook.Snapshot snapshot(SubscriptionStatus status, LocalDateTime expiresAt,
			Boolean autoRenew) {
		return new SubscriptionWebhook.Snapshot(status.name(), expiresAt, autoRenew);
	}

	public static SubscriptionRecheck recheck(String orderId, SubscriptionStatus status, LocalDateTime expiresAt,
			boolean autoRenew) {
		return new SubscriptionRecheck(orderId, status.name(), expiresAt, autoRenew);
	}
}
