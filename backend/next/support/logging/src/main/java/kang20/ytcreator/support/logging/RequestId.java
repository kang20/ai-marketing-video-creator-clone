package kang20.ytcreator.support.logging;

import java.util.UUID;

public final class RequestId {

	public static final String MDC_KEY = "requestId";

	private static final int LENGTH = 8;

	private RequestId() {
	}

	public static String next() {
		return UUID.randomUUID().toString().substring(0, LENGTH);
	}
}
