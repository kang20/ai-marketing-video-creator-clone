package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminTargetFixture;
import kang20.ytcreator.domain.admin.model.AdminOrder;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.storage.db.payment.PaymentEntity;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminOrderServiceTest extends ContextTest {

	private static final Long MISSING = Long.MAX_VALUE;

	@Autowired
	private AdminOrderService orderService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PaymentRepository paymentRepository;

	@BeforeEach
	void clean() {
		paymentRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("admin-050")
	@DisplayName("주문 목록은 그 사용자에게 지급한 주문만 최근 것부터 담는다")
	void 주문_목록은_그_사용자의_지급한_주문만_담는다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();
		Long other = AdminTargetFixture.user(userRepository).getId();
		PaymentEntity credit = savePayment(userId, "credit-1", ProductType.CREDIT);
		savePayment(other, "credit-1", ProductType.CREDIT);
		PaymentEntity subscription = savePayment(userId, "subscription-monthly", ProductType.SUBSCRIPTION);

		List<AdminOrder> orders = orderService.findAll(userId);

		assertThat(orders).extracting(AdminOrder::orderId)
			.containsExactly(subscription.getOrderId(), credit.getOrderId());
	}

	@Test
	@Verification("admin-050")
	@DisplayName("주문마다 주문 식별자 · 상품 코드 · 상품 유형 · 지급 시각을 담는다")
	void 주문마다_상품과_지급_시각을_담는다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();
		PaymentEntity payment = savePayment(userId, "credit-1", ProductType.CREDIT);

		List<AdminOrder> orders = orderService.findAll(userId);

		assertThat(orders).singleElement()
			.extracting(AdminOrder::orderId, AdminOrder::sku, AdminOrder::productType, AdminOrder::grantedAt)
			.containsExactly(payment.getOrderId(), "credit-1", ProductType.CREDIT,
				paymentRepository.findById(payment.getId()).orElseThrow().getCreatedAt());
	}

	@Test
	@DisplayName("주문이 없는 사용자의 주문 목록은 비어 있다")
	void 주문이_없으면_비어_있다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();

		List<AdminOrder> orders = orderService.findAll(userId);

		assertThat(orders).isEmpty();
	}

	@Test
	@DisplayName("없는 사용자의 주문을 조회하면 ADMIN_003 이다")
	void 없는_사용자의_주문_조회는_ADMIN_003_이다() {
		ThrowingCallable find = () -> orderService.findAll(MISSING);

		assertThat(catchThrowable(find)).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.ADMIN_USER_NOT_FOUND));
	}

	private PaymentEntity savePayment(Long userId, String sku, ProductType productType) {
		return paymentRepository.save(
			new PaymentEntity(AdminTargetFixture.orderId("payment"), userId, sku, productType));
	}
}
