package kang20.ytcreator.domain.admin;

import java.util.concurrent.atomic.AtomicLong;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.NicknameFixture;

public final class AdminTargetFixture {

	public static final AdminAccount OPERATOR = new AdminAccount(7L, "partner", AdminGrade.OPERATOR);

	private static final AtomicLong SEQ = new AtomicLong();

	private AdminTargetFixture() {
	}

	public static UserEntity user(UserRepository userRepository) {
		return userRepository.save(new UserEntity(AnonymousKeyFixture.unique("admin-target"), NicknameFixture.unique()));
	}

	public static Long userWithBalance(UserRepository userRepository, CreditBalanceRepository balanceRepository) {
		Long userId = user(userRepository).getId();
		balanceRepository.save(CreditBalanceEntity.open(userId));
		return userId;
	}

	public static Long newKey() {
		return SEQ.incrementAndGet();
	}

	public static String orderId(String label) {
		return "order-" + label + "-" + SEQ.incrementAndGet();
	}
}
