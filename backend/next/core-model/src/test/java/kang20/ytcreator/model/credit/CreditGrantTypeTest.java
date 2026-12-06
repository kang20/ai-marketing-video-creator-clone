package kang20.ytcreator.model.credit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreditGrantTypeTest {

	@Test
	@DisplayName("지급 종류는 주문 · 수동 · 가입 셋이다")
	void 지급_종류는_셋이다() {
		CreditGrantType[] types = CreditGrantType.values();

		assertThat(types).extracting(Enum::name).containsExactly("ORDER", "MANUAL", "SIGNUP");
	}
}
