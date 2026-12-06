package kang20.ytcreator.model.payment;

public final class OrderIdFormat {

	private static final int VISIBLE_PREFIX = 4;

	private static final String MASK = "***";

	private OrderIdFormat() {
	}

	public static String mask(String raw) {
		if (raw == null || raw.length() < VISIBLE_PREFIX) {
			return MASK;
		}
		return raw.substring(0, VISIBLE_PREFIX) + MASK;
	}
}
