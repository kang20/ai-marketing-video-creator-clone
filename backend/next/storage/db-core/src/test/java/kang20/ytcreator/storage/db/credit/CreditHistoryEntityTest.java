package kang20.ytcreator.storage.db.credit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreditHistoryEntityTest {

	private static final Long USER_ID = 42L;

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private static final String GRANT_ID = "admin-grant-5f0c2a0e-7d1b-4f43-9a55-2c3c1c9e0b11";

	private static final String SIGNUP_GRANT_ID = "signup-grant-0b6c6f1e-3a52-4d0e-9a3e-0f3a6b1d2c44";

	private static final Long ADMIN_ACCOUNT_ID = 7L;

	@Test
	@Verification("credit-015")
	@DisplayName("지급 이력은 사용자 식별자 · 주문 식별자 · 지급 전 잔고 · 지급 후 잔고로 만든다")
	void 지급_이력을_만든다() {
		CreditHistoryEntity history = CreditHistoryEntity.order(USER_ID, ORDER_ID, 2L, 3L);

		assertThat(history)
			.extracting(CreditHistoryEntity::getUserId, CreditHistoryEntity::getOrderId,
				CreditHistoryEntity::getBeforeBalance, CreditHistoryEntity::getAfterBalance)
			.containsExactly(USER_ID, ORDER_ID, 2L, 3L);
	}

	@Test
	@Verification("credit-016")
	@DisplayName("사용자 식별자 없이는 지급 이력을 만들 수 없다")
	void 사용자_식별자는_필수다() {
		ThrowingCallable create = () -> CreditHistoryEntity.order(null, ORDER_ID, 0L, 1L);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("credit-016")
	@DisplayName("주문 식별자 없이는 지급 이력을 만들 수 없다")
	void 주문_식별자는_필수다() {
		ThrowingCallable create = () -> CreditHistoryEntity.order(USER_ID, null, 0L, 1L);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("credit-016")
	@DisplayName("지급 전 잔고 없이는 지급 이력을 만들 수 없다")
	void 지급_전_잔고는_필수다() {
		ThrowingCallable create = () -> CreditHistoryEntity.order(USER_ID, ORDER_ID, null, 1L);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("credit-016")
	@DisplayName("지급 후 잔고 없이는 지급 이력을 만들 수 없다")
	void 지급_후_잔고는_필수다() {
		ThrowingCallable create = () -> CreditHistoryEntity.order(USER_ID, ORDER_ID, 0L, null);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("credit-016")
	@DisplayName("지급 전 잔고는 음수일 수 없다")
	void 지급_전_잔고는_음수일_수_없다() {
		ThrowingCallable create = () -> CreditHistoryEntity.order(USER_ID, ORDER_ID, -1L, 1L);

		assertThatThrownBy(create).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("credit-016")
	@DisplayName("지급 후 잔고는 음수일 수 없다")
	void 지급_후_잔고는_음수일_수_없다() {
		ThrowingCallable create = () -> CreditHistoryEntity.order(USER_ID, ORDER_ID, 0L, -1L);

		assertThatThrownBy(create).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("credit-042")
	@DisplayName("주문 지급의 지급 이력에는 지급한 운영자가 없다")
	void 주문_지급_이력에는_운영자가_없다() {
		CreditHistoryEntity history = CreditHistoryEntity.order(USER_ID, ORDER_ID, 0L, 1L);

		assertThat(history.getAdminAccountId()).isNull();
	}

	@Test
	@Verification("credit-042")
	@DisplayName("운영자 수동 지급의 지급 이력에는 지급 식별자와 지급한 운영자가 담긴다")
	void 수동_지급_이력에는_지급_식별자와_운영자가_담긴다() {
		CreditHistoryEntity history = CreditHistoryEntity.manual(USER_ID, GRANT_ID, 0L, 3L, ADMIN_ACCOUNT_ID);

		assertThat(history)
			.extracting(CreditHistoryEntity::getOrderId, CreditHistoryEntity::getAfterBalance,
				CreditHistoryEntity::getAdminAccountId)
			.containsExactly(GRANT_ID, 3L, ADMIN_ACCOUNT_ID);
	}

	@Test
	@Verification({"credit-042", "credit-050"})
	@DisplayName("운영자 수동 지급의 지급 이력은 지급한 운영자 없이 만들 수 없다")
	void 수동_지급_이력은_운영자가_필수다() {
		ThrowingCallable create = () -> CreditHistoryEntity.manual(USER_ID, GRANT_ID, 0L, 1L, null);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("credit-050")
	@DisplayName("지급 이력은 공개 생성자 없이 지급 종류별 생성 메서드로만 만든다 — 지급 종류가 빈 이력은 만들 수 없다")
	void 지급_이력은_종류별_생성_메서드로만_만든다() {
		Constructor<?>[] constructors = CreditHistoryEntity.class.getDeclaredConstructors();

		assertThat(constructors).noneMatch(constructor -> Modifier.isPublic(constructor.getModifiers()));
	}

	@Test
	@Verification("credit-050")
	@DisplayName("지급 종류별 생성 메서드는 각자의 지급 종류를 채운다")
	void 생성_메서드는_지급_종류를_채운다() {
		List<CreditHistoryEntity> histories = List.of(
			CreditHistoryEntity.order(USER_ID, ORDER_ID, 0L, 1L),
			CreditHistoryEntity.manual(USER_ID, GRANT_ID, 0L, 1L, ADMIN_ACCOUNT_ID),
			CreditHistoryEntity.signup(USER_ID, SIGNUP_GRANT_ID, 0L, 3L));

		assertThat(histories).extracting(CreditHistoryEntity::getGrantType)
			.containsExactly(CreditGrantType.ORDER, CreditGrantType.MANUAL, CreditGrantType.SIGNUP);
	}

	@Test
	@Verification("credit-050")
	@DisplayName("주문 지급 · 가입 지급의 생성 메서드는 운영자를 받지 않고 운영자가 빈 이력을 만든다")
	void 주문_가입_지급에는_운영자가_없다() throws Exception {
		Method order = CreditHistoryEntity.class.getMethod("order", Long.class, String.class, Long.class, Long.class);
		Method signup = CreditHistoryEntity.class.getMethod("signup", Long.class, String.class, Long.class, Long.class);

		CreditHistoryEntity ordered = CreditHistoryEntity.order(USER_ID, ORDER_ID, 0L, 1L);
		CreditHistoryEntity signedUp = CreditHistoryEntity.signup(USER_ID, SIGNUP_GRANT_ID, 0L, 3L);

		assertThat(List.of(order, signup)).extracting(Method::getParameterCount).containsOnly(4);
		assertThat(List.of(ordered, signedUp)).extracting(CreditHistoryEntity::getAdminAccountId).containsOnlyNulls();
	}

	@Test
	@Verification("credit-020")
	@DisplayName("지급 이력에는 상태를 바꾸는 공개 행위가 없다")
	void 상태를_바꾸는_공개_행위가_없다() {
		List<Method> declared = Arrays.asList(CreditHistoryEntity.class.getDeclaredMethods());

		assertThat(declared)
			.filteredOn(method -> Modifier.isPublic(method.getModifiers()))
			.filteredOn(method -> !Modifier.isStatic(method.getModifiers()))
			.extracting(Method::getName)
			.allMatch(name -> name.startsWith("get"));
	}
}
