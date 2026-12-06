package kang20.ytcreator.storage.db.credit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.Optional;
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
class CreditBalanceRepositoryTest {

	private static final Long USER_ID = 9201L;

	private static final Long OTHER_USER_ID = 9202L;

	@Autowired
	private CreditBalanceRepository repository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	@DisplayName("잔량은 balance 컬럼 하나로 그대로 왕복한다")
	void 왕복() {
		insertBalanceRow(USER_ID, 5L);

		Optional<CreditBalanceEntity> found = repository.findByUserId(USER_ID);

		assertThat(found).hasValueSatisfying(row -> assertThat(row.getBalance()).isEqualTo(5L));
	}

	@Test
	@Verification("credit-036")
	@DisplayName("음수 잔량 행은 읽는 순간 터진다 — 하이드레이션도 생성자를 탄다")
	void 음수_행은_읽히지_않는다() {
		insertBalanceRow(USER_ID, -1L);

		ThrowingCallable read = () -> repository.findAll();

		assertThatThrownBy(read).hasRootCauseInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("잔고 행은 0 으로 저장되고 같은 사용자 식별자로 찾는다")
	void 잔고_행을_저장하고_찾는다() {
		repository.saveAndFlush(CreditBalanceEntity.open(USER_ID));

		Optional<CreditBalanceEntity> found = repository.findByUserId(USER_ID);

		assertThat(found).hasValueSatisfying(row -> assertThat(row)
			.extracting(CreditBalanceEntity::getUserId, CreditBalanceEntity::getBalance)
			.containsExactly(USER_ID, 0L));
	}

	@Test
	@Verification("credit-012")
	@DisplayName("같은 사용자의 잔고 행은 둘일 수 없다 — UNIQUE 가 사용자마다 하나를 보장한다")
	void 같은_사용자의_잔고_행은_둘일_수_없다() {
		repository.saveAndFlush(CreditBalanceEntity.open(USER_ID));

		ThrowingCallable again = () -> repository.saveAndFlush(CreditBalanceEntity.open(USER_ID));

		assertThatThrownBy(again).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("credit-011")
	@DisplayName("다른 사용자의 잔고 행은 각각 남는다")
	void 다른_사용자의_잔고_행은_각각_남는다() {
		repository.saveAndFlush(CreditBalanceEntity.open(USER_ID));

		repository.saveAndFlush(CreditBalanceEntity.open(OTHER_USER_ID));

		assertThat(repository.findAll()).extracting(CreditBalanceEntity::getUserId)
			.containsExactlyInAnyOrder(USER_ID, OTHER_USER_ID);
	}

	@Test
	@DisplayName("쓰기 락 조회는 그 사용자의 잔고 행을 돌려준다")
	void 쓰기_락_조회() {
		repository.saveAndFlush(CreditBalanceEntity.open(USER_ID));

		Optional<CreditBalanceEntity> locked = repository.findWithLockByUserId(USER_ID);

		assertThat(locked).hasValueSatisfying(row -> assertThat(row.getUserId()).isEqualTo(USER_ID));
	}

	@Test
	@DisplayName("모르는 사용자의 잔고는 빈 결과다")
	void 모르는_사용자의_잔고는_빈_결과다() {
		Optional<CreditBalanceEntity> found = repository.findByUserId(USER_ID);

		assertThat(found).isEmpty();
	}

	private void insertBalanceRow(Long userId, long balance) {
		LocalDateTime now = LocalDateTime.now();
		jdbcTemplate.update(
			"insert into credit_balances (user_id, balance, status, created_at, updated_at) values (?, ?, 'ACTIVE', ?, ?)",
			userId, balance, now, now);
	}
}
