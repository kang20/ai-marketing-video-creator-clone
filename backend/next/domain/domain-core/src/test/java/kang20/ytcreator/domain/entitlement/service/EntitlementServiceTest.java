package kang20.ytcreator.domain.entitlement.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.stream.Stream;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class EntitlementServiceTest {

	private static final Long USER_ID = 42L;

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private final EntitlementProductGranter credit = granterOf(ProductType.CREDIT);

	private final EntitlementProductGranter subscription = granterOf(ProductType.SUBSCRIPTION);

	@Test
	@Verification("entitlement-002")
	@DisplayName("횟수권 지급 요청은 횟수권을 맡은 구현에 넘긴다")
	void 횟수권은_횟수권_구현에_넘긴다() {
		EntitlementService service = serviceWith(credit, subscription);

		service.grant(USER_ID, ProductType.CREDIT, ORDER_ID);

		verify(credit).grant(anyLong(), anyString());
	}

	@Test
	@Verification("entitlement-002")
	@DisplayName("기간권 지급 요청은 기간권을 맡은 구현에 넘긴다")
	void 기간권은_기간권_구현에_넘긴다() {
		EntitlementService service = serviceWith(credit, subscription);

		service.grant(USER_ID, ProductType.SUBSCRIPTION, ORDER_ID);

		verify(subscription).grant(anyLong(), anyString());
	}

	@Test
	@Verification("entitlement-003")
	@DisplayName("한 주문으로 다른 유형의 구현은 부르지 않는다")
	void 다른_유형의_구현은_부르지_않는다() {
		EntitlementService service = serviceWith(credit, subscription);

		service.grant(USER_ID, ProductType.CREDIT, ORDER_ID);

		verify(subscription, never()).grant(anyLong(), anyString());
	}

	@Test
	@Verification("entitlement-004")
	@DisplayName("사용자 식별자와 주문 식별자를 그대로 넘긴다")
	void 식별자를_그대로_넘긴다() {
		EntitlementService service = serviceWith(credit, subscription);

		service.grant(USER_ID, ProductType.CREDIT, ORDER_ID);

		verify(credit).grant(USER_ID, ORDER_ID);
	}

	@Test
	@Verification("entitlement-005")
	@DisplayName("맡은 구현이 실패하면 이용권 지급도 실패한다")
	void 맡은_구현이_실패하면_지급도_실패한다() {
		EntitlementService service = serviceWith(credit, subscription);
		IllegalStateException failure = new IllegalStateException("잔량 갱신 실패");
		doThrow(failure).when(credit).grant(anyLong(), anyString());

		assertThatThrownBy(() -> service.grant(USER_ID, ProductType.CREDIT, ORDER_ID))
			.isSameAs(failure);
	}

	@Test
	@DisplayName("맡은 구현이 없는 상품 유형은 지급하지 못한다")
	void 맡은_구현이_없는_유형은_지급하지_못한다() {
		EntitlementService service = serviceWith(credit);

		assertThatThrownBy(() -> service.grant(USER_ID, ProductType.SUBSCRIPTION, ORDER_ID))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("entitlement-036")
	@DisplayName("지급하지 못한 이유에 주문 식별자 원문이 실리지 않는다")
	void 실패_메시지에_주문_식별자_원문이_없다() {
		EntitlementService service = serviceWith(credit);

		assertThatThrownBy(() -> service.grant(USER_ID, ProductType.SUBSCRIPTION, ORDER_ID))
			.hasMessageNotContaining(ORDER_ID);
	}

	@Test
	@DisplayName("같은 상품 유형을 맡는 구현이 둘이면 조립에 실패한다")
	void 같은_유형을_맡는_구현이_둘이면_조립에_실패한다() {
		EntitlementProductGranter another = granterOf(ProductType.CREDIT);

		assertThatThrownBy(() -> serviceWith(credit, another))
			.isInstanceOf(IllegalStateException.class);
	}

	private static EntitlementProductGranter granterOf(ProductType type) {
		EntitlementProductGranter granter = mock(EntitlementProductGranter.class);
		when(granter.supportedType()).thenReturn(type);
		return granter;
	}

	private static EntitlementService serviceWith(EntitlementProductGranter... granters) {
		ObjectProvider<EntitlementProductGranter> provider = mock();
		when(provider.stream()).thenReturn(Stream.of(granters));
		return new EntitlementService(provider);
	}
}
