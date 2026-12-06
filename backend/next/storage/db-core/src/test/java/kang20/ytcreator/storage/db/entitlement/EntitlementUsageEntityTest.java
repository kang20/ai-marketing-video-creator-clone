package kang20.ytcreator.storage.db.entitlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntitlementUsageEntityTest {

	private static final Long USER_ID = 42L;

	private static final Long USAGE_KEY = 17L;

	@Test
	@Verification("entitlement-027")
	@DisplayName("이용 기록은 사용자 · 이용 키 · 이용권 종류로 예약 상태에서 연다")
	void 이용_기록은_예약_상태로_연다() {
		EntitlementUsageEntity usage = reserved();

		assertThat(usage)
			.extracting(EntitlementUsageEntity::getUserId, EntitlementUsageEntity::getUsageKey,
				EntitlementUsageEntity::getProductType, EntitlementUsageEntity::getState)
			.containsExactly(USER_ID, USAGE_KEY, ProductType.CREDIT, UsageState.RESERVED);
	}

	@Test
	@Verification("entitlement-028")
	@DisplayName("사용자 식별자 없이는 이용 기록을 열 수 없다")
	void 사용자_식별자는_필수다() {
		ThrowingCallable open = () -> new EntitlementUsageEntity(null, USAGE_KEY, ProductType.CREDIT);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("entitlement-028")
	@DisplayName("이용 키 없이는 이용 기록을 열 수 없다")
	void 이용_키는_필수다() {
		ThrowingCallable open = () -> new EntitlementUsageEntity(USER_ID, null, ProductType.CREDIT);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("entitlement-028")
	@DisplayName("이용권 종류 없이는 이용 기록을 열 수 없다")
	void 이용권_종류는_필수다() {
		ThrowingCallable open = () -> new EntitlementUsageEntity(USER_ID, USAGE_KEY, null);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("entitlement-016")
	@DisplayName("예약한 이용을 확정하면 확정 상태가 된다")
	void 예약을_확정한다() {
		EntitlementUsageEntity usage = reserved();

		usage.confirm();

		assertThat(usage.getState()).isEqualTo(UsageState.CONFIRMED);
	}

	@Test
	@Verification("entitlement-020")
	@DisplayName("예약한 이용을 반환하면 반환 상태가 된다")
	void 예약을_반환한다() {
		EntitlementUsageEntity usage = reserved();

		usage.release();

		assertThat(usage.getState()).isEqualTo(UsageState.RELEASED);
	}

	@Test
	@Verification("entitlement-018")
	@DisplayName("반환한 이용은 확정할 수 없다")
	void 반환한_이용은_확정할_수_없다() {
		EntitlementUsageEntity usage = reserved();
		usage.release();

		ThrowingCallable confirm = usage::confirm;

		assertThatThrownBy(confirm).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("entitlement-023")
	@DisplayName("확정한 이용은 반환할 수 없다")
	void 확정한_이용은_반환할_수_없다() {
		EntitlementUsageEntity usage = reserved();
		usage.confirm();

		ThrowingCallable release = usage::release;

		assertThatThrownBy(release).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("entitlement-017")
	@DisplayName("확정한 이용은 다시 확정할 수 없다")
	void 확정한_이용은_다시_확정할_수_없다() {
		EntitlementUsageEntity usage = reserved();
		usage.confirm();

		ThrowingCallable confirm = usage::confirm;

		assertThatThrownBy(confirm).isInstanceOf(IllegalStateException.class);
	}

	private static EntitlementUsageEntity reserved() {
		return new EntitlementUsageEntity(USER_ID, USAGE_KEY, ProductType.CREDIT);
	}
}
