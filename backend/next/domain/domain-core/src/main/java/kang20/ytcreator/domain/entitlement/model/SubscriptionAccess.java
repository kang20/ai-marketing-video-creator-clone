package kang20.ytcreator.domain.entitlement.model;

public record SubscriptionAccess(Standing standing, String orderId) {

	public enum Standing {
		ALIVE,
		STALE,
		NONE
	}

	public static SubscriptionAccess alive() {
		return new SubscriptionAccess(Standing.ALIVE, null);
	}

	public static SubscriptionAccess stale(String orderId) {
		return new SubscriptionAccess(Standing.STALE, orderId);
	}

	public static SubscriptionAccess none() {
		return new SubscriptionAccess(Standing.NONE, null);
	}

	public boolean isAlive() {
		return standing == Standing.ALIVE;
	}

	public boolean isStale() {
		return standing == Standing.STALE;
	}
}
