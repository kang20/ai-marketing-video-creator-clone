package kang20.ytcreator.domain.entitlement;

import java.util.concurrent.atomic.AtomicLong;

public final class EntitlementFixture {

	private static final AtomicLong USAGE_KEY_SEQ = new AtomicLong(70000L);

	private EntitlementFixture() {
	}

	public static Long newUsageKey() {
		return USAGE_KEY_SEQ.incrementAndGet();
	}
}
