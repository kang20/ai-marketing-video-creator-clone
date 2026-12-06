package kang20.ytcreator.storage.db.credit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@Tag("context")
@DataJpaTest
class CreditHistoryRepositoryTest {

	private static final Long USER_ID = 42L;

	private static final Long OTHER_USER_ID = 99L;

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private static final String OTHER_ORDER_ID = "other-order";

	@Autowired
	private CreditHistoryRepository repository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	@Verification("credit-015")
	@DisplayName("주문 식별자로 지급 이력을 저장하고 같은 값으로 찾는다")
	void 주문_식별자로_저장하고_찾는다() {
		save(USER_ID, ORDER_ID);

		Optional<CreditHistoryEntity> found = repository.findByOrderId(ORDER_ID);

		assertThat(found).hasValueSatisfying(history -> assertThat(history)
			.extracting(CreditHistoryEntity::getUserId, CreditHistoryEntity::getOrderId,
				CreditHistoryEntity::getBeforeBalance, CreditHistoryEntity::getAfterBalance)
			.containsExactly(USER_ID, ORDER_ID, 0L, 1L));
	}

	@Test
	@Verification({"credit-018", "credit-033"})
	@DisplayName("같은 주문 식별자의 지급 이력은 두 번 저장되지 않는다 — UNIQUE 가 재지급을 막는다")
	void 같은_주문의_지급_이력은_두_번_저장되지_않는다() {
		save(USER_ID, ORDER_ID);

		ThrowingCallable again = () -> save(USER_ID, ORDER_ID);

		assertThatThrownBy(again).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification({"credit-019", "credit-033"})
	@DisplayName("사용자가 달라도 같은 주문 식별자의 지급 이력은 거부된다")
	void 사용자가_달라도_같은_주문은_거부된다() {
		save(USER_ID, ORDER_ID);

		ThrowingCallable byOther = () -> save(OTHER_USER_ID, ORDER_ID);

		assertThatThrownBy(byOther).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("credit-014")
	@DisplayName("다른 주문의 지급 이력은 같은 사용자여도 각각 남는다")
	void 다른_주문의_지급_이력은_각각_남는다() {
		save(USER_ID, ORDER_ID);

		save(USER_ID, OTHER_ORDER_ID);

		assertThat(repository.findAll()).extracting(CreditHistoryEntity::getOrderId)
			.containsExactlyInAnyOrder(ORDER_ID, OTHER_ORDER_ID);
	}

	@Test
	@DisplayName("사용자의 지급 이력을 모두 찾는다 — 다른 사용자의 이력은 섞이지 않는다")
	void 사용자의_지급_이력을_모두_찾는다() {
		save(USER_ID, ORDER_ID);
		save(USER_ID, OTHER_ORDER_ID);
		save(OTHER_USER_ID, "someone-else-order");

		List<CreditHistoryEntity> histories = repository.findAllByUserId(USER_ID);

		assertThat(histories).extracting(CreditHistoryEntity::getOrderId)
			.containsExactlyInAnyOrder(ORDER_ID, OTHER_ORDER_ID);
	}

	@Test
	@DisplayName("사용자의 최근 지급 이력 50건을 최근 것부터 찾는다")
	void 최근_지급_이력_50건을_최근_것부터_찾는다() {
		for (int i = 0; i < 51; i++) {
			save(USER_ID, "order-" + i);
		}
		save(OTHER_USER_ID, "someone-else-order");

		List<CreditHistoryEntity> histories = repository.findTop50ByUserIdOrderByIdDesc(USER_ID);

		assertThat(histories).hasSize(50).extracting(CreditHistoryEntity::getOrderId)
			.startsWith("order-50", "order-49").doesNotContain("order-0", "someone-else-order");
	}

	@Test
	@Verification("credit-042")
	@DisplayName("운영자 수동 지급의 지급 이력은 지급한 운영자와 함께 저장된다")
	void 수동_지급_이력은_운영자와_함께_저장된다() {
		CreditHistoryEntity saved = repository.saveAndFlush(
			CreditHistoryEntity.manual(USER_ID, "admin-grant-1", 0L, 2L, 7L));

		assertThat(repository.findById(saved.getId())).hasValueSatisfying(history ->
			assertThat(history.getAdminAccountId()).isEqualTo(7L));
	}

	@Test
	@Verification("credit-015")
	@DisplayName("지급 시각은 생성 시각이다 — 별도 컬럼을 두지 않는다")
	void 지급_시각은_생성_시각이다() {
		CreditHistoryEntity saved = save(USER_ID, ORDER_ID);

		boolean hasGrantedAtField = Arrays.stream(CreditHistoryEntity.class.getDeclaredFields())
			.anyMatch(field -> field.getName().equals("grantedAt"));

		assertThat(saved.getCreatedAt()).isNotNull();
		assertThat(hasGrantedAtField).isFalse();
	}

	@Test
	@Verification("credit-052")
	@DisplayName("지급 종류는 저장소에 종류 이름 문자열로 저장된다")
	void 지급_종류는_이름_문자열로_저장된다() {
		CreditHistoryEntity saved = repository.saveAndFlush(
			CreditHistoryEntity.signup(USER_ID, "signup-grant-1", 0L, 3L));

		String stored = jdbcTemplate.queryForObject(
			"select grant_type from credit_histories where id = ?", String.class, saved.getId());

		assertThat(stored).isEqualTo("SIGNUP");
	}

	@Test
	@Verification("credit-052")
	@DisplayName("저장된 지급 종류는 다시 같은 종류로 읽힌다")
	void 지급_종류는_같은_종류로_읽힌다() {
		insertHistoryRow(ORDER_ID, "MANUAL", 7L);

		Optional<CreditHistoryEntity> found = repository.findByOrderId(ORDER_ID);

		assertThat(found).hasValueSatisfying(history ->
			assertThat(history.getGrantType()).isEqualTo(CreditGrantType.MANUAL));
	}

	@Test
	@Verification("credit-053")
	@DisplayName("저장소에 모르는 지급 종류 값이 있으면 읽는 순간 실패한다")
	void 모르는_지급_종류는_읽는_순간_실패한다() {
		insertHistoryRow(ORDER_ID, "GIFT", null);

		ThrowingCallable read = () -> repository.findAll();

		assertThatThrownBy(read).hasRootCauseInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("모르는 주문 식별자의 지급 이력은 빈 결과다")
	void 모르는_주문의_지급_이력은_빈_결과다() {
		Optional<CreditHistoryEntity> found = repository.findByOrderId("unknown-order");

		assertThat(found).isEmpty();
	}

	private void insertHistoryRow(String orderId, String grantType, Long adminAccountId) {
		LocalDateTime now = LocalDateTime.now();
		jdbcTemplate.update("insert into credit_histories (user_id, order_id, grant_type, before_balance, after_balance,"
				+ " admin_account_id, status, created_at, updated_at) values (?, ?, ?, 0, 1, ?, 'ACTIVE', ?, ?)",
			USER_ID, orderId, grantType, adminAccountId, now, now);
	}

	private CreditHistoryEntity save(Long userId, String orderId) {
		return repository.saveAndFlush(CreditHistoryEntity.order(userId, orderId, 0L, 1L));
	}
}
