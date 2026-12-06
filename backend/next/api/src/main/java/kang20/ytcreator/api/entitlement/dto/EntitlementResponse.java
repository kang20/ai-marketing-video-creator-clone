package kang20.ytcreator.api.entitlement.dto;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.entitlement.model.EntitlementStatus;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;

public record EntitlementResponse(boolean usable, long credits, Subscription subscription) {

	public static EntitlementResponse of(EntitlementStatus status) {
		return new EntitlementResponse(status.usable(), status.credits(),
			Subscription.of(status.subscription(), status.subscriptionExpiresAt()));
	}

	public record Subscription(SubscriptionAccess.Standing standing, LocalDateTime expiresAt, String orderId) {

		public static Subscription of(SubscriptionAccess access, LocalDateTime expiresAt) {
			return new Subscription(access.standing(), expiresAt, access.orderId());
		}
	}
}
