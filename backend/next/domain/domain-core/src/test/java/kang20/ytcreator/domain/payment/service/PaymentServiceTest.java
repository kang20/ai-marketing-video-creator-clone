package kang20.ytcreator.domain.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.entitlement.service.EntitlementService;
import kang20.ytcreator.domain.payment.model.GrantResult;
import kang20.ytcreator.domain.payment.model.TossOrderStatus;
import kang20.ytcreator.domain.payment.model.TossOrderStatus.OrderStatus;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.payment.PaymentEntity;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class PaymentServiceTest extends ContextTest {

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private static final UserContext OWNER = new UserContext(42L);

	private static final UserContext OTHER = new UserContext(99L);

	private static final String ONE_TIME_SKU = "test.one-time";

	private static final String SUBSCRIPTION_SKU = "test.subscription";

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private PaymentRepository paymentRepository;

	@MockitoBean
	private EntitlementService entitlementService;

	@MockitoBean
	private TossOrderClient tossOrderClient;

	@BeforeEach
	void clean() {
		paymentRepository.deleteAll();
	}

	@Test
	@Verification("payment-001")
	@DisplayName("결제된 주문은 원장에 남고 상품 유형을 돌려준다")
	void 결제된_주문은_상품_유형을_돌려준다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);

		GrantResult result = paymentService.grant(OWNER, ORDER_ID);

		assertThat(result).isEqualTo(new GrantResult(true, ORDER_ID, ProductType.CREDIT));
	}

	@Test
	@Verification("payment-003")
	@DisplayName("지급한 주문은 요청한 사용자를 소유자로 원장에 남긴다")
	void 지급한_주문은_요청자를_소유자로_남긴다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);

		paymentService.grant(OWNER, ORDER_ID);

		assertThat(paymentRepository.findByOrderId(ORDER_ID)).hasValueSatisfying(order -> assertThat(order)
			.extracting(PaymentEntity::getUserId, PaymentEntity::getSku)
			.containsExactly(OWNER.userId(), ONE_TIME_SKU));
	}

	@Test
	@Verification("payment-001")
	@DisplayName("구독 주문도 같은 원장에 남는다")
	void 구독_주문도_같은_원장에_남는다() {
		tossAnswers(OrderStatus.PURCHASED, SUBSCRIPTION_SKU);

		GrantResult result = paymentService.grant(OWNER, ORDER_ID);

		assertThat(result.productType()).isEqualTo(ProductType.SUBSCRIPTION);
	}

	@Test
	@Verification("payment-014")
	@DisplayName("PAYMENT_COMPLETED 도 지급 대상이다")
	void PAYMENT_COMPLETED_도_지급_대상이다() {
		tossAnswers(OrderStatus.PAYMENT_COMPLETED, ONE_TIME_SKU);

		GrantResult result = paymentService.grant(OWNER, ORDER_ID);

		assertThat(result.granted()).isTrue();
	}

	@Test
	@Verification("payment-008")
	@DisplayName("같은 주문을 다시 요청해도 성공이고, 원장은 한 번만 늘어난다")
	void 같은_주문의_재요청은_원장을_늘리지_않는다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		paymentService.grant(OWNER, ORDER_ID);

		paymentService.grant(OWNER, ORDER_ID);

		assertThat(paymentRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("payment-009")
	@DisplayName("재요청의 응답은 처음 지급의 응답과 같다")
	void 재요청의_응답은_처음과_같다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		GrantResult first = paymentService.grant(OWNER, ORDER_ID);

		GrantResult again = paymentService.grant(OWNER, ORDER_ID);

		assertThat(again).isEqualTo(first);
	}

	@Test
	@Verification("payment-010")
	@DisplayName("이미 지급된 주문은 토스를 부르지 않는다")
	void 이미_지급된_주문은_토스를_부르지_않는다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		paymentService.grant(OWNER, ORDER_ID);
		clearInvocations(tossOrderClient);

		paymentService.grant(OWNER, ORDER_ID);

		verify(tossOrderClient, never()).statusOf(any());
	}

	@Test
	@Verification("payment-012")
	@DisplayName("남의 주문에 지급을 요청하면 거부된다 — 선점 위반")
	void 남의_주문은_선점_위반이다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		paymentService.grant(OWNER, ORDER_ID);

		ThrowingCallable byOther = () -> paymentService.grant(OTHER, ORDER_ID);

		assertRejected(byOther, ErrorType.ORDER_OWNED_BY_OTHER);
	}

	@Test
	@Verification("payment-012")
	@DisplayName("선점 위반으로 거부돼도 주문의 소유자는 바뀌지 않는다")
	void 선점_위반은_소유자를_바꾸지_않는다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		paymentService.grant(OWNER, ORDER_ID);

		rejectQuietly(() -> paymentService.grant(OTHER, ORDER_ID));

		assertThat(paymentRepository.findByOrderId(ORDER_ID))
			.hasValueSatisfying(order -> assertThat(order.getUserId()).isEqualTo(OWNER.userId()));
	}

	@Test
	@Verification("payment-035")
	@DisplayName("거부 메시지에 주문 식별자 원문이 실리지 않는다")
	void 거부_메시지에_원문이_없다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		paymentService.grant(OWNER, ORDER_ID);

		ThrowingCallable byOther = () -> paymentService.grant(OTHER, ORDER_ID);

		assertThatThrownBy(byOther).hasMessageNotContaining(ORDER_ID);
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
	@DisplayName("지급할 수 없는 주문은 상태별 코드로 거부한다")
	void 지급할_수_없는_주문은_상태별로_거부한다(OrderStatus status, ErrorType expected) {
		tossAnswers(status, ONE_TIME_SKU);

		ThrowingCallable grant = () -> paymentService.grant(OWNER, ORDER_ID);

		assertRejected(grant, expected);
	}

	@Test
	@Verification("payment-019")
	@DisplayName("거부된 주문은 원장에 남지 않는다")
	void 거부된_주문은_원장에_남지_않는다() {
		tossAnswers(OrderStatus.FAILED, ONE_TIME_SKU);

		rejectQuietly(() -> paymentService.grant(OWNER, ORDER_ID));

		assertThat(paymentRepository.count()).isZero();
	}

	@Test
	@Verification("payment-020")
	@DisplayName("주문을 확인하지 못하면 지급하지 않는다")
	void 확인하지_못하면_지급하지_않는다() {
		when(tossOrderClient.statusOf(any())).thenReturn(TossOrderStatus.unavailable());

		ThrowingCallable grant = () -> paymentService.grant(OWNER, ORDER_ID);

		assertRejected(grant, ErrorType.PAYMENT_UNVERIFIED);
	}

	@Test
	@Verification("payment-030")
	@DisplayName("모르는 상품 코드는 지급하지 않는다")
	void 모르는_상품_코드는_지급하지_않는다() {
		tossAnswers(OrderStatus.PURCHASED, "someone.else.product");

		ThrowingCallable grant = () -> paymentService.grant(OWNER, ORDER_ID);

		assertRejected(grant, ErrorType.ORDER_NOT_FOUND);
	}

	@Test
	@Verification("payment-030")
	@DisplayName("상품 코드가 없으면 지급하지 않는다")
	void 상품_코드가_없으면_지급하지_않는다() {
		tossAnswers(OrderStatus.PURCHASED, null);

		ThrowingCallable grant = () -> paymentService.grant(OWNER, ORDER_ID);

		assertRejected(grant, ErrorType.ORDER_NOT_FOUND);
	}

	@Test
	@Verification("payment-032")
	@DisplayName("횟수권 주문을 처음 지급하면 이용권 지급을 횟수권으로 요청한다")
	void 횟수권_지급을_요청한다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);

		paymentService.grant(OWNER, ORDER_ID);

		verify(entitlementService).grant(OWNER.userId(), ProductType.CREDIT, ORDER_ID);
	}

	@Test
	@Verification("payment-032")
	@DisplayName("기간권 주문을 처음 지급하면 이용권 지급을 기간권으로 요청한다")
	void 기간권_지급을_요청한다() {
		tossAnswers(OrderStatus.PURCHASED, SUBSCRIPTION_SKU);

		paymentService.grant(OWNER, ORDER_ID);

		verify(entitlementService).grant(OWNER.userId(), ProductType.SUBSCRIPTION, ORDER_ID);
	}

	@Test
	@Verification("payment-033")
	@DisplayName("재요청은 이용권 지급을 다시 요청하지 않는다")
	void 재요청은_이용권_지급을_다시_요청하지_않는다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		paymentService.grant(OWNER, ORDER_ID);
		clearInvocations(entitlementService);

		paymentService.grant(OWNER, ORDER_ID);

		verifyNoInteractions(entitlementService);
	}

	@Test
	@Verification("payment-033")
	@DisplayName("거부된 주문은 이용권 지급을 요청하지 않는다")
	void 거부된_주문은_이용권_지급을_요청하지_않는다() {
		tossAnswers(OrderStatus.REFUNDED, ONE_TIME_SKU);

		rejectQuietly(() -> paymentService.grant(OWNER, ORDER_ID));

		verifyNoInteractions(entitlementService);
	}

	@Test
	@Verification({"payment-034", "entitlement-001"})
	@DisplayName("이용권 지급이 실패하면 지급 기록도 남지 않는다 — 함께 성공하거나 함께 실패한다")
	void 이용권_지급이_실패하면_지급_기록도_남지_않는다() {
		tossAnswers(OrderStatus.PURCHASED, ONE_TIME_SKU);
		doThrow(new IllegalStateException("이용권 지급 실패"))
			.when(entitlementService).grant(anyLong(), any(ProductType.class), anyString());

		assertThatThrownBy(() -> paymentService.grant(OWNER, ORDER_ID)).isInstanceOf(IllegalStateException.class);

		assertThat(paymentRepository.count()).isZero();
	}

	private void tossAnswers(OrderStatus status, String sku) {
		when(tossOrderClient.statusOf(any())).thenReturn(TossOrderStatus.of(status.name(), sku));
	}

	private static void assertRejected(ThrowingCallable call, ErrorType expected) {
		assertThatThrownBy(call).isInstanceOfSatisfying(CoreException.class,
			rejected -> assertThat(rejected.getErrorType()).isEqualTo(expected));
	}

	private static void rejectQuietly(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(CoreException.class);
	}
}
