package kang20.ytcreator.model.entitlement;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UsageStateTest {

	@Test
	@Verification("entitlement-029")
	@DisplayName("이용 상태는 예약(RESERVED) · 확정(CONFIRMED) · 반환(RELEASED) 셋뿐이다")
	void 이용_상태는_셋뿐이다() {
		UsageState[] states = UsageState.values();

		assertThat(states).containsExactly(UsageState.RESERVED, UsageState.CONFIRMED, UsageState.RELEASED);
	}
}
