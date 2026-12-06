package kang20.ytcreator.domain.payment.model;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.domain.payment.model.TossOrderStatus.OrderStatus;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TossOrderStatusTest {

	private static final String SKU = "ait.0000010000.af647449.3bd55cfd00.0000000475";

	@Test
	@Verification("payment-018")
	@DisplayName("상태가 없으면 ERROR 로 접는다 — 상태를 모르면 지급 대상이 아니다")
	void 상태가_없으면_ERROR_다() {
		TossOrderStatus status = TossOrderStatus.of(null, SKU);

		assertThat(status.status()).isEqualTo(OrderStatus.ERROR);
	}

	@Test
	@DisplayName("상태가 없어도 토스가 답했으면 확인은 된 것이다")
	void 상태가_없어도_확인은_된_것이다() {
		TossOrderStatus status = TossOrderStatus.of(null, SKU);

		assertThat(status.available()).isTrue();
	}

	@Test
	@Verification("payment-018")
	@DisplayName("미문서화 상태 문자열은 ERROR 로 접는다")
	void 미문서화_상태는_ERROR_다() {
		TossOrderStatus status = TossOrderStatus.of("BRAND_NEW_STATUS", SKU);

		assertThat(status.status()).isEqualTo(OrderStatus.ERROR);
	}

	@Test
	@DisplayName("확인 실패는 상태도 상품 코드도 없고 지급 대상이 아니다")
	void 확인_실패는_비어_있다() {
		TossOrderStatus status = TossOrderStatus.unavailable();

		assertThat(status).isEqualTo(new TossOrderStatus(false, null, null));
	}

	@ParameterizedTest(name = "{0} → grantable={1}")
	@CsvSource({
		"PURCHASED,         true",
		"PAYMENT_COMPLETED, true",
		"ORDER_IN_PROGRESS, false",
		"FAILED,            false",
		"REFUNDED,          false",
		"NOT_FOUND,         false",
		"MINIAPP_MISMATCH,  false",
		"ERROR,             false"
	})
	@Verification("payment-014")
	@DisplayName("지급 대상은 PURCHASED·PAYMENT_COMPLETED 둘뿐이다")
	void 지급_대상은_두_상태뿐이다(OrderStatus orderStatus, boolean expected) {
		TossOrderStatus status = TossOrderStatus.of(orderStatus.name(), SKU);

		assertThat(status.grantable()).isEqualTo(expected);
	}

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource({
		"ORDER_IN_PROGRESS, PAYMENT_IN_PROGRESS",
		"FAILED,            PAYMENT_NOT_COMPLETED",
		"REFUNDED,          PAYMENT_NOT_COMPLETED",
		"NOT_FOUND,         ORDER_NOT_FOUND",
		"MINIAPP_MISMATCH,  ORDER_NOT_FOUND",
		"ERROR,             PAYMENT_UNVERIFIED"
	})
	@Verification({"payment-015", "payment-016", "payment-017", "payment-018"})
	@DisplayName("지급할 수 없는 상태는 상태별 오류로 바뀐다")
	void 지급할_수_없는_상태는_상태별_오류다(OrderStatus orderStatus, ErrorType expected) {
		TossOrderStatus status = TossOrderStatus.of(orderStatus.name(), SKU);

		assertThat(status.rejection()).isEqualTo(expected);
	}
}
