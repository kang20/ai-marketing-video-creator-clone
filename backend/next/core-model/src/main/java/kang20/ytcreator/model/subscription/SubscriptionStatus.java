package kang20.ytcreator.model.subscription;

import java.util.Arrays;
import java.util.Optional;

public enum SubscriptionStatus {
	ACTIVE,
	IN_GRACE_PERIOD,
	ON_HOLD,
	PAUSED,
	EXPIRED,
	REVOKED;

	public static Optional<SubscriptionStatus> from(String raw) {
		return Arrays.stream(values())
			.filter(status -> status.name().equals(raw))
			.findFirst();
	}
}
