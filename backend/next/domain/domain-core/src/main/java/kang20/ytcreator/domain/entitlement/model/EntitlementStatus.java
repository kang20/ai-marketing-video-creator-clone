package kang20.ytcreator.domain.entitlement.model;

import java.time.LocalDateTime;

public record EntitlementStatus(long credits, SubscriptionAccess subscription, LocalDateTime subscriptionExpiresAt) {

	public boolean usable() {
		return subscription.isAlive() || (!subscription.isStale() && credits >= 1);
	}
}
