package kang20.ytcreator.domain.admin.model;

import java.time.LocalDateTime;
import kang20.ytcreator.model.subscription.SubscriptionStatus;

public record AdminSubscription(String orderId, SubscriptionStatus status, LocalDateTime expiresAt,
		boolean autoRenew, LocalDateTime lastWebhookOccurredAt) {
}
