package kang20.ytcreator.storage.db.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.Optional;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.UniqueRace;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@Tag("context")
@DataJpaTest
class PaymentRepositoryTest {

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private static final String OTHER_ORDER_ID = "other-order";

	private static final Long OWNER = 42L;

	private static final Long OTHER = 99L;

	private static final String SKU = "ait.0000010000.af647449.3bd55cfd00.0000000475";

	@Autowired
	private PaymentRepository repository;

	@Test
	@Verification({"payment-003", "payment-038"})
	@DisplayName("주문 식별자로 저장하고 같은 값으로 찾는다 — 값 객체가 컬럼을 오간다")
	void 주문_식별자로_저장하고_찾는다() {
		save(ORDER_ID, OWNER);

		Optional<PaymentEntity> found = repository.findByOrderId(ORDER_ID);

		assertThat(found).hasValueSatisfying(order -> assertThat(order)
			.extracting(PaymentEntity::getOrderId, PaymentEntity::getUserId, PaymentEntity::getSku, PaymentEntity::getProductType)
			.containsExactly(ORDER_ID, OWNER, SKU, ProductType.CREDIT));
	}

	@Test
	@Verification("payment-008")
	@DisplayName("같은 주문 식별자는 두 번 저장되지 않는다 — UNIQUE 가 멱등의 근거다")
	void 같은_주문_식별자는_두_번_저장되지_않는다() {
		save(ORDER_ID, OWNER);

		ThrowingCallable again = () -> save(ORDER_ID, OWNER);

		assertThatThrownBy(again).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("payment-011")
	@DisplayName("같은 주문 식별자의 거부는 UNIQUE 위반으로 판별된다 — 경쟁 판정이 이 판별에 기댄다")
	void 같은_주문_식별자의_거부는_UNIQUE_위반이다() {
		save(ORDER_ID, OWNER);

		ThrowingCallable again = () -> save(ORDER_ID, OWNER);

		assertThatThrownBy(again).isInstanceOfSatisfying(DataIntegrityViolationException.class,
			violation -> assertThat(UniqueRace.isUniqueViolation(violation)).isTrue());
	}

	@Test
	@Verification("payment-012")
	@DisplayName("소유자가 달라도 같은 주문 식별자는 거부된다")
	void 소유자가_달라도_같은_주문_식별자는_거부된다() {
		save(ORDER_ID, OWNER);

		ThrowingCallable byOther = () -> save(ORDER_ID, OTHER);

		assertThatThrownBy(byOther).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("payment-007")
	@DisplayName("다른 주문 식별자는 같은 사용자여도 각각 남는다 — 재구매는 새 주문이다")
	void 재구매는_새_주문이다() {
		save(ORDER_ID, OWNER);

		save(OTHER_ORDER_ID, OWNER);

		assertThat(repository.findAll()).extracting(PaymentEntity::getOrderId)
			.containsExactlyInAnyOrder(ORDER_ID, OTHER_ORDER_ID);
	}

	@Test
	@Verification("payment-006")
	@DisplayName("지급 일시는 생성 일시다 — 별도 컬럼을 두지 않는다")
	void 지급_일시는_생성_일시다() {
		PaymentEntity saved = save(ORDER_ID, OWNER);

		boolean hasGrantedAtField = Arrays.stream(PaymentEntity.class.getDeclaredFields())
			.anyMatch(field -> field.getName().equals("grantedAt"));

		assertThat(saved.getCreatedAt()).isNotNull();
		assertThat(hasGrantedAtField).isFalse();
	}

	@Test
	@DisplayName("모르는 주문 식별자는 빈 결과다 — 미지급 주문의 선판정 경로")
	void 모르는_주문_식별자는_빈_결과다() {
		Optional<PaymentEntity> found = repository.findByOrderId("unknown-order");

		assertThat(found).isEmpty();
	}

	private PaymentEntity save(String orderId, Long userId) {
		return repository.saveAndFlush(new PaymentEntity(orderId, userId, SKU, ProductType.CREDIT));
	}
}
