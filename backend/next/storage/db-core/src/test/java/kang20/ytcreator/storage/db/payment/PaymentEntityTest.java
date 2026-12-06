package kang20.ytcreator.storage.db.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PaymentEntityTest {

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private static final Long OWNER = 42L;

	private static final Long OTHER = 99L;

	private static final String SKU = "ait.0000010000.af647449.3bd55cfd00.0000000475";

	@Test
	@Verification("payment-003")
	@DisplayName("지급은 검증된 주문 정보로 원장 한 행을 만든다")
	void 검증된_주문_정보로_원장_행을_만든다() {
		PaymentEntity order = new PaymentEntity(ORDER_ID, OWNER, SKU, ProductType.CREDIT);

		assertThat(order)
			.extracting(PaymentEntity::getOrderId, PaymentEntity::getUserId, PaymentEntity::getSku, PaymentEntity::getProductType)
			.containsExactly(ORDER_ID, OWNER, SKU, ProductType.CREDIT);
	}

	@Test
	@Verification("payment-008")
	@DisplayName("소유자가 같으면 재요청이다")
	void 소유자가_같으면_재요청이다() {
		PaymentEntity order = new PaymentEntity(ORDER_ID, OWNER, SKU, ProductType.CREDIT);

		boolean owned = order.ownedBy(OWNER);

		assertThat(owned).isTrue();
	}

	@Test
	@Verification("payment-012")
	@DisplayName("소유자가 다르면 선점 위반이다 — 남의 주문은 가로챌 수 없다")
	void 소유자가_다르면_선점_위반이다() {
		PaymentEntity order = new PaymentEntity(ORDER_ID, OWNER, SKU, ProductType.CREDIT);

		boolean owned = order.ownedBy(OTHER);

		assertThat(owned).isFalse();
	}

	@Test
	@Verification("payment-003")
	@DisplayName("구독 주문도 같은 원장에 남는다 — 상품 유형만 다르다")
	void 구독_주문도_같은_원장에_남는다() {
		PaymentEntity order = new PaymentEntity(ORDER_ID, OWNER, SKU, ProductType.SUBSCRIPTION);

		ProductType productType = order.getProductType();

		assertThat(productType).isEqualTo(ProductType.SUBSCRIPTION);
	}

	@Test
	@Verification("payment-006")
	@DisplayName("주문에는 상태를 바꾸는 공개 행위가 없다")
	void 상태를_바꾸는_공개_행위가_없다() {
		List<Method> declared = Arrays.asList(PaymentEntity.class.getDeclaredMethods());

		assertThat(declared)
			.filteredOn(method -> Modifier.isPublic(method.getModifiers()))
			.extracting(Method::getName)
			.allMatch(name -> name.startsWith("get") || name.equals("ownedBy"));
	}

	@Test
	@DisplayName("주문 식별자 없이는 만들 수 없다")
	void 주문_식별자는_필수다() {
		ThrowingCallable create = () -> new PaymentEntity(null, OWNER, SKU, ProductType.CREDIT);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@DisplayName("소유자 없이는 만들 수 없다")
	void 소유자는_필수다() {
		ThrowingCallable create = () -> new PaymentEntity(ORDER_ID, null, SKU, ProductType.CREDIT);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@DisplayName("상품 코드 없이는 만들 수 없다")
	void 상품_코드는_필수다() {
		ThrowingCallable create = () -> new PaymentEntity(ORDER_ID, OWNER, null, ProductType.CREDIT);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@DisplayName("상품 유형 없이는 만들 수 없다")
	void 상품_유형은_필수다() {
		ThrowingCallable create = () -> new PaymentEntity(ORDER_ID, OWNER, SKU, null);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}
}
