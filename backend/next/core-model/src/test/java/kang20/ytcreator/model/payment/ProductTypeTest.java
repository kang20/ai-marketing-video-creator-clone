package kang20.ytcreator.model.payment;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductTypeTest {

	@Test
	@Verification("payment-029")
	@DisplayName("상품 유형은 횟수권(CREDIT)과 기간권(SUBSCRIPTION) 둘뿐이다")
	void 상품_유형은_둘뿐이다() {
		ProductType[] types = ProductType.values();

		assertThat(types).containsExactly(ProductType.CREDIT, ProductType.SUBSCRIPTION);
	}
}
