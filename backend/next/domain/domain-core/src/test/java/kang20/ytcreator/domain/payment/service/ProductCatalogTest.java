package kang20.ytcreator.domain.payment.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProductCatalogTest {

	private static final String ONE_TIME = "one.time";

	private static final String SUBSCRIPTION = "subscription.monthly";

	@Test
	@Verification("payment-029")
	@DisplayName("설정한 상품 코드는 유형으로 판별된다")
	void 설정한_상품_코드는_유형으로_판별된다() {
		ProductCatalog catalog = new ProductCatalog(ONE_TIME, SUBSCRIPTION);

		Optional<ProductType> type = catalog.typeOf(ONE_TIME);

		assertThat(type).contains(ProductType.CREDIT);
	}

	@Test
	@Verification("payment-029")
	@DisplayName("기간권 상품 코드는 SUBSCRIPTION 으로 판별된다")
	void 기간권_상품_코드는_SUBSCRIPTION_이다() {
		ProductCatalog catalog = new ProductCatalog(ONE_TIME, SUBSCRIPTION);

		Optional<ProductType> type = catalog.typeOf(SUBSCRIPTION);

		assertThat(type).contains(ProductType.SUBSCRIPTION);
	}

	@Test
	@Verification("payment-030")
	@DisplayName("카탈로그에 없는 상품 코드는 판별되지 않는다 — 남의 상품이다")
	void 카탈로그에_없는_상품_코드는_판별되지_않는다() {
		ProductCatalog catalog = new ProductCatalog(ONE_TIME, SUBSCRIPTION);

		Optional<ProductType> type = catalog.typeOf("someone.else");

		assertThat(type).isEmpty();
	}

	@ParameterizedTest(name = "sku=[{0}]")
	@ValueSource(strings = {"", "   "})
	@Verification({"payment-030", "payment-031"})
	@DisplayName("상품 코드를 비우면 미노출 상품이다 — 빈 sku 주문도 판별되지 않는다")
	void 상품_코드를_비우면_미노출_상품이다(String blank) {
		ProductCatalog catalog = new ProductCatalog(blank, blank);

		Optional<ProductType> type = catalog.typeOf(blank);

		assertThat(type).isEmpty();
	}

	@Test
	@Verification("payment-031")
	@DisplayName("설정이 아예 없으면 어떤 상품 코드도 판별되지 않는다")
	void 설정이_없으면_판별되지_않는다() {
		ProductCatalog catalog = new ProductCatalog(null, null);

		Optional<ProductType> type = catalog.typeOf(ONE_TIME);

		assertThat(type).isEmpty();
	}

	@Test
	@Verification("payment-030")
	@DisplayName("토스가 상품 코드를 주지 않으면 판별되지 않는다")
	void 상품_코드가_없으면_판별되지_않는다() {
		ProductCatalog catalog = new ProductCatalog(ONE_TIME, SUBSCRIPTION);

		Optional<ProductType> type = catalog.typeOf(null);

		assertThat(type).isEmpty();
	}
}
