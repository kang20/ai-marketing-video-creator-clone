package kang20.ytcreator.domain.subscription.model;

import java.time.LocalDateTime;

public record SubscriptionRecheck(String orderId, String status, LocalDateTime expiresAt, boolean autoRenew) {
}
