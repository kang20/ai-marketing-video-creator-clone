package kang20.ytcreator.domain.entitlement.model;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntitlementUsageTest {

	private static final Long USER_ID = 42L;

	private static final Long USAGE_KEY = 7L;

	@Test
	@Verification("entitlement-029")
	@DisplayName("예약 상태에서만 예약 중이다")
	void 예약_상태에서만_예약_중이다() {
		EntitlementUsage confirmed = usage(ProductType.CREDIT, UsageState.CONFIRMED);

		assertThat(confirmed)
			.extracting(EntitlementUsage::isReserved, EntitlementUsage::isReleased)
			.containsExactly(false, false);
	}

	@Test
	@Verification("entitlement-029")
	@DisplayName("예약 상태의 이용은 예약 중이다")
	void 예약_상태는_예약_중이다() {
		EntitlementUsage reserved = usage(ProductType.CREDIT, UsageState.RESERVED);

		assertThat(reserved)
			.extracting(EntitlementUsage::isReserved, EntitlementUsage::isConfirmed, EntitlementUsage::isReleased)
			.containsExactly(true, false, false);
	}

	@Test
	@Verification("entitlement-029")
	@DisplayName("확정 상태의 이용은 확정이다")
	void 확정_상태는_확정이다() {
		EntitlementUsage confirmed = usage(ProductType.CREDIT, UsageState.CONFIRMED);

		assertThat(confirmed.isConfirmed()).isTrue();
	}

	@Test
	@Verification("entitlement-029")
	@DisplayName("반환 상태의 이용은 반환이다")
	void 반환_상태는_반환이다() {
		EntitlementUsage released = usage(ProductType.CREDIT, UsageState.RELEASED);

		assertThat(released)
			.extracting(EntitlementUsage::isReserved, EntitlementUsage::isConfirmed, EntitlementUsage::isReleased)
			.containsExactly(false, false, true);
	}

	@Test
	@Verification("entitlement-027")
	@DisplayName("횟수권으로 한 이용은 횟수권을 쓴다")
	void 횟수권_이용은_횟수권을_쓴다() {
		EntitlementUsage credit = usage(ProductType.CREDIT, UsageState.RESERVED);

		assertThat(credit.usesCredit()).isTrue();
	}

	@Test
	@Verification("entitlement-027")
	@DisplayName("기간권으로 한 이용은 횟수권을 쓰지 않는다")
	void 기간권_이용은_횟수권을_쓰지_않는다() {
		EntitlementUsage subscription = usage(ProductType.SUBSCRIPTION, UsageState.RESERVED);

		assertThat(subscription.usesCredit()).isFalse();
	}

	private static EntitlementUsage usage(ProductType productType, UsageState state) {
		return new EntitlementUsage(USER_ID, USAGE_KEY, productType, state);
	}
}
