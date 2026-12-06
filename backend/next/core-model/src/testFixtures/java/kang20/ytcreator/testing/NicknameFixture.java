package kang20.ytcreator.testing;

import java.util.concurrent.atomic.AtomicInteger;

public final class NicknameFixture {

	private static final AtomicInteger SEQ = new AtomicInteger();

	private NicknameFixture() {
	}

	public static String unique() {
		return "테스트닉네임" + SEQ.incrementAndGet();
	}
}
