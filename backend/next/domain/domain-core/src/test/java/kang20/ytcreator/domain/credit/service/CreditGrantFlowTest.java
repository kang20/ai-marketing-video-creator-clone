package kang20.ytcreator.domain.credit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.domain.payment.model.GrantResult;
import kang20.ytcreator.domain.payment.model.TossOrderStatus;
import kang20.ytcreator.domain.payment.model.TossOrderStatus.OrderStatus;
import kang20.ytcreator.domain.payment.service.PaymentService;
import kang20.ytcreator.domain.payment.service.TossOrderClient;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class CreditGrantFlowTest extends ContextTest {

	private static final String ONE_TIME_SKU = "test.one-time";

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private PaymentRepository paymentRepository;

	@Autowired
	private CreditBalanceRepository creditBalanceRepository;

	@Autowired
	private CreditHistoryRepository creditHistoryRepository;

	@MockitoBean
	private TossOrderClient tossOrderClient;

	private UserContext user;

	@BeforeEach
	void clean() {
		paymentRepository.deleteAll();
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		user = new UserContext(CreditFixture.newUserId());
		CreditFixture.openBalance(creditBalanceRepository, user.userId());
		when(tossOrderClient.statusOf(any())).thenReturn(TossOrderStatus.of(OrderStatus.PURCHASED.name(), ONE_TIME_SKU));
	}

	@Test
	@Verification("credit-001")
	@DisplayName("단건 지급이 확정되면 그 사용자의 잔량 행이 1 로 생긴다")
	void 단건_지급_첫_흐름() {
		paymentService.grant(user, CreditFixture.orderId("flow-first"));

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification({"credit-002", "payment-007"})
	@DisplayName("다른 주문으로 또 지급되면 잔량이 1 오른다")
	void 두_번째_주문_증가_흐름() {
		paymentService.grant(user, CreditFixture.orderId("flow-two-first"));

		paymentService.grant(user, CreditFixture.orderId("flow-two-second"));

		assertThat(balanceOf(user)).isEqualTo(2L);
	}

	@Test
	@Verification({"payment-008", "payment-033"})
	@DisplayName("같은 주문의 재요청은 성공으로 답하되 이벤트를 다시 발행하지 않고 잔량도 그대로다")
	void 재요청_멱등() {
		String orderId = CreditFixture.orderId("flow-replay");
		paymentService.grant(user, orderId);

		GrantResult replay = paymentService.grant(user, orderId);

		assertThat(replay.granted()).isTrue();
		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("credit-014")
	@DisplayName("지급이 확정되면 그 주문의 지급 이력이 남는다")
	void 지급이_확정되면_이력이_남는다() {
		String orderId = CreditFixture.orderId("flow-history");

		paymentService.grant(user, orderId);

		assertThat(creditHistoryRepository.findByOrderId(orderId))
			.hasValueSatisfying(history -> assertThat(history.getUserId()).isEqualTo(user.userId()));
	}

	@Test
	@Verification({"credit-004", "payment-034"})
	@DisplayName("횟수권 지급이 실패하면 결제 지급 기록도 남지 않는다 — 함께 성공하거나 함께 실패한다")
	void 횟수권_지급이_실패하면_지급_기록도_남지_않는다() {
		UserContext unregistered = new UserContext(CreditFixture.newUserId());
		String orderId = CreditFixture.orderId("flow-no-row");

		assertThatThrownBy(() -> paymentService.grant(unregistered, orderId)).isInstanceOf(IllegalStateException.class);

		assertThat(paymentRepository.findByOrderId(orderId)).isEmpty();
	}

	private Long balanceOf(UserContext user) {
		return creditBalanceRepository.findByUserId(user.userId()).orElseThrow().getBalance();
	}
}
