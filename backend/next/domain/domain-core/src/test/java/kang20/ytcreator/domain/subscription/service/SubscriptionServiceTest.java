package kang20.ytcreator.domain.subscription.service;

import static kang20.ytcreator.domain.subscription.SubscriptionFixture.snapshot;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.statusChanged;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.ACTIVE;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.EXPIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.domain.payment.model.GrantResult;
import kang20.ytcreator.domain.payment.model.TossOrderStatus.OrderStatus;
import kang20.ytcreator.domain.payment.model.TossOrderStatus;
import kang20.ytcreator.domain.payment.service.PaymentService;
import kang20.ytcreator.domain.payment.service.TossOrderClient;
import kang20.ytcreator.domain.subscription.SubscriptionFixture;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class SubscriptionServiceTest extends SubscriptionServiceTestSupport {

	private static final String ONE_TIME_SKU = "test.one-time";

	private static final String SUBSCRIPTION_SKU = "test.subscription";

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

	@BeforeEach
	void cleanPayments() {
		paymentRepository.deleteAll();
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		CreditFixture.openBalance(creditBalanceRepository, user.userId());
	}

	@Test
	@Verification("subscription-054")
	@DisplayName("기간권은 SUBSCRIPTION 지급을 맡는다")
	void 기간권은_SUBSCRIPTION_을_맡는다() {
		ProductType supported = subscriptionService.supportedType();

		assertThat(supported).isEqualTo(ProductType.SUBSCRIPTION);
	}

	@Test
	@Verification("subscription-001")
	@DisplayName("S1 — 개시하면 ACTIVE · 결제일+31일 추정 만료 · 웹훅 미수신으로 태어난다")
	void 개시하면_활성으로_태어난다() {
		subscriptionService.grant(user.userId(), order);

		assertThat(rowOf(order))
			.extracting(SubscriptionEntity::getUserId, SubscriptionEntity::getOrderId,
				SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::isAutoRenew,
				SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(user.userId(), order, ACTIVE, true, null);
	}

	@Test
	@Verification("subscription-001")
	@DisplayName("개시 시 추정 만료는 주입된 Clock 기준 +31일이다")
	void 추정_만료는_개시_시각에서_31일_뒤다() {
		LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

		subscriptionService.grant(user.userId(), order);

		assertThat(rowOf(order).getExpiresAt())
			.isBetween(before.plusDays(31), LocalDateTime.now().plusSeconds(1).plusDays(31));
	}

	@Test
	@Verification("subscription-001")
	@DisplayName("S1 — 구독 지급이 확정되면 ACTIVE·추정 만료·웹훅 미수신으로 구독이 생긴다")
	void 구독_지급이_확정되면_구독이_생긴다() {
		String paid = SubscriptionFixture.orderId("flow-s1");
		tossAnswers(SUBSCRIPTION_SKU);

		paymentService.grant(user, paid);

		assertThat(subscriptionRepository.findByOrderId(paid)).hasValueSatisfying(row -> assertThat(row)
			.extracting(SubscriptionEntity::getUserId, SubscriptionEntity::getSubscriptionStatus,
				SubscriptionEntity::isAutoRenew, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(user.userId(), SubscriptionStatus.ACTIVE, true, null));
	}

	@Test
	@Verification("subscription-001")
	@DisplayName("구독 지급으로 생긴 구독의 만료는 추정 만료다")
	void 구독_지급의_만료는_추정_만료다() {
		String paid = SubscriptionFixture.orderId("flow-expiry");
		tossAnswers(SUBSCRIPTION_SKU);

		paymentService.grant(user, paid);

		assertThat(subscriptionRepository.findByOrderId(paid).orElseThrow().getExpiresAt())
			.isAfter(LocalDateTime.now().plusDays(30));
	}

	@Test
	@Verification("subscription-002")
	@DisplayName("S2 — 단건 지급은 횟수권만 올리고 구독을 만들지 않는다")
	void 단건_지급은_구독을_만들지_않는다() {
		tossAnswers(ONE_TIME_SKU);

		paymentService.grant(user, SubscriptionFixture.orderId("flow-s2"));

		assertThat(subscriptionRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-002")
	@DisplayName("구독 지급은 이벤트를 발행하지 않고 잔량 행도 생기지 않는다")
	void 구독_지급은_횟수권을_건드리지_않는다() {
		tossAnswers(SUBSCRIPTION_SKU);

		paymentService.grant(user, SubscriptionFixture.orderId("flow-no-credit"));

		assertThat(creditBalanceRepository.findByUserId(user.userId()).orElseThrow().getBalance()).isZero();
		assertThat(creditHistoryRepository.findAllByUserId(user.userId())).isEmpty();
	}

	@Test
	@Verification({"subscription-003", "payment-034"})
	@DisplayName("구독 개시가 실패하면 결제 지급 기록도 남지 않는다 — 함께 성공하거나 함께 실패한다")
	void 구독_개시가_실패하면_지급_기록도_남지_않는다() {
		String paid = SubscriptionFixture.orderId("flow-rollback");
		SubscriptionFixture.open(subscriptionRepository, SubscriptionFixture.newUserId(), paid,
			LocalDateTime.now().plusDays(31));
		tossAnswers(SUBSCRIPTION_SKU);

		assertThatThrownBy(() -> paymentService.grant(user, paid))
			.isInstanceOf(DataIntegrityViolationException.class);

		assertThat(paymentRepository.findByOrderId(paid)).isEmpty();
	}

	@Test
	@Verification({"subscription-003", "subscription-055"})
	@DisplayName("SubscriptionService.grant 는 기본 전파의 @Transactional 이다 — 구독 개시가 이용권 지급 트랜잭션에서 함께 쓰인다")
	void grant_는_기본_전파의_트랜잭션이다() throws Exception {
		Method grant = SubscriptionService.class.getDeclaredMethod("grant", Long.class, String.class);

		Transactional transactional = grant.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}

	@Test
	@Verification("subscription-004")
	@DisplayName("같은 주문의 개시가 다시 오면 실패한다")
	void 같은_주문의_개시가_다시_오면_실패한다() {
		subscriptionService.grant(user.userId(), order);

		ThrowingCallable again = () -> subscriptionService.grant(user.userId(), order);

		assertThatThrownBy(again).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("subscription-004")
	@DisplayName("같은 주문의 개시가 다시 와도 구독은 한 행뿐이고 만료를 다시 밀지 않는다")
	void 같은_주문의_재개시는_행을_더하지_않는다() {
		subscriptionService.grant(user.userId(), order);
		LocalDateTime firstExpiry = rowOf(order).getExpiresAt();

		failQuietly(() -> subscriptionService.grant(user.userId(), order));

		assertThat(subscriptionRepository.findAll())
			.singleElement().extracting(SubscriptionEntity::getExpiresAt).isEqualTo(firstExpiry);
	}

	@Test
	@Verification({"subscription-004", "payment-008", "payment-033"})
	@DisplayName("S3 — 같은 구독 주문의 재요청은 이벤트를 다시 발행하지 않고 구독도 하나뿐이다")
	void 재요청은_구독을_다시_열지_않는다() {
		String paid = SubscriptionFixture.orderId("flow-s3");
		tossAnswers(SUBSCRIPTION_SKU);
		paymentService.grant(user, paid);

		GrantResult replay = paymentService.grant(user, paid);

		assertThat(replay).isEqualTo(new GrantResult(true, paid, ProductType.SUBSCRIPTION));
		assertThat(subscriptionRepository.findAllByUserId(user.userId())).hasSize(1);
	}

	@Test
	@Verification("subscription-005")
	@DisplayName("S5 — 만료된 구독이 있어도 다른 주문으로 재구독하면 새 계약이 열린다")
	void 만료된_구독이_있어도_재구독하면_새_계약이_열린다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(EXPIRED, FIRST, false)));
		String second = SubscriptionFixture.orderId("second");

		subscriptionService.grant(user.userId(), second);

		assertThat(subscriptionRepository.findAllByUserId(user.userId()))
			.extracting(SubscriptionEntity::getOrderId).containsExactlyInAnyOrder(order, second);
	}

	@Test
	@Verification("subscription-005")
	@DisplayName("S5 — 재구독하면 옛 계약이 남은 채 새 계약이 따로 쌓인다")
	void 재구독하면_옛_계약이_그대로_남는다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(EXPIRED, FIRST, false)));
		String second = SubscriptionFixture.orderId("latest");

		subscriptionService.grant(user.userId(), second);

		assertThat(List.of(rowOf(order).getSubscriptionStatus(), rowOf(second).getSubscriptionStatus()))
			.containsExactly(EXPIRED, ACTIVE);
	}

	@Test
	@Verification({"subscription-005", "payment-007"})
	@DisplayName("S5 — 같은 사용자가 다른 주문으로 재구독하면 원장도 구독도 두 건이 된다")
	void 재구독은_원장도_구독도_두_건이다() {
		String first = SubscriptionFixture.orderId("flow-s5-first");
		String second = SubscriptionFixture.orderId("flow-s5-second");
		tossAnswers(SUBSCRIPTION_SKU);
		paymentService.grant(user, first);

		paymentService.grant(user, second);

		assertThat(paymentRepository.findByOrderId(second)).isPresent();
		assertThat(subscriptionRepository.findAllByUserId(user.userId()))
			.extracting(SubscriptionEntity::getOrderId).containsExactlyInAnyOrder(first, second);
	}

	@Test
	@Verification("subscription-005")
	@DisplayName("S5 경계 — 다른 사용자의 구독은 서로 간섭하지 않는다")
	void 다른_사용자의_구독은_섞이지_않는다() {
		Long other = SubscriptionFixture.newUserId();
		subscriptionService.grant(user.userId(), order);

		subscriptionService.grant(other, SubscriptionFixture.orderId("other-user"));

		assertThat(subscriptionRepository.findAllByUserId(user.userId())).hasSize(1);
	}

	private void tossAnswers(String sku) {
		when(tossOrderClient.statusOf(any())).thenReturn(TossOrderStatus.of(OrderStatus.PURCHASED.name(), sku));
	}
}
