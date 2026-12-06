package kang20.ytcreator.domain.subscription.model;

import java.time.Duration;
import java.time.LocalDateTime;
import kang20.ytcreator.model.subscription.SubscriptionStatus;

public record Subscription(
	Long userId,
	String orderId,
	SubscriptionStatus status,
	LocalDateTime expiresAt
) {

	private static final Duration EXPIRY_BUFFER = Duration.ofDays(3);

	public boolean isAlive(LocalDateTime now) {
		return switch (status) {
			case ACTIVE -> !bufferedExpiryPassed(now);
			case IN_GRACE_PERIOD -> true;
			case ON_HOLD, PAUSED, EXPIRED, REVOKED -> false;
		};
	}

	public boolean isStale(LocalDateTime now) {
		return status == SubscriptionStatus.ACTIVE && bufferedExpiryPassed(now);
	}

	private boolean bufferedExpiryPassed(LocalDateTime now) {
		return now.isAfter(expiresAt.plus(EXPIRY_BUFFER));
	}
}
