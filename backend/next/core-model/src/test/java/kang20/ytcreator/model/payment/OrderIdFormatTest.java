package kang20.ytcreator.model.payment;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderIdFormatTest {

	private static final String RAW = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	@Test
	@Verification("payment-037")
	@DisplayName("앞 4자만 남긴다")
	void 앞_4자만_남긴다() {
		String masked = OrderIdFormat.mask("abcdefgh");

		assertThat(masked).isEqualTo("abcd***");
	}

	@ParameterizedTest(name = "\"{0}\" → 전부 가린다")
	@NullSource
	@ValueSource(strings = {"a", "ab", "abc"})
	@Verification("payment-037")
	@DisplayName("4자 미만은 전부 가린다")
	void 사자_미만은_전부_가린다(String shortValue) {
		String masked = OrderIdFormat.mask(shortValue);

		assertThat(masked).isEqualTo("***");
	}

	@Test
	@Verification("payment-037")
	@DisplayName("마스킹한 값에는 주문 식별자 원문이 남지 않는다")
	void 마스킹한_값에는_원문이_없다() {
		String masked = OrderIdFormat.mask(RAW);

		assertThat(masked).doesNotContain(RAW);
	}
}
