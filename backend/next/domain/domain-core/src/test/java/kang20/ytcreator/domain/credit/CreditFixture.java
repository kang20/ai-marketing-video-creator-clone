package kang20.ytcreator.domain.credit;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;

public final class CreditFixture {

	private static final AtomicLong USER_SEQ = new AtomicLong(9000L);

	private static final AtomicInteger ORDER_SEQ = new AtomicInteger();

	private CreditFixture() {
	}

	public static Long newUserId() {
		return USER_SEQ.incrementAndGet();
	}

	public static String orderId(String label) {
		return "credit-" + label + "-" + ORDER_SEQ.incrementAndGet();
	}

	public static CreditBalanceEntity openBalance(CreditBalanceRepository repository, Long userId) {
		return repository.save(CreditBalanceEntity.open(userId));
	}
}
