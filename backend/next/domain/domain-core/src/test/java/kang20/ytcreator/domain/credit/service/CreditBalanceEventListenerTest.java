package kang20.ytcreator.domain.credit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.model.AuthUser;
import kang20.ytcreator.domain.auth.service.UserWriter;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.model.auth.UserRegistered;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryEntity;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.NicknameFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Import(UserWriter.class)
@RecordApplicationEvents
class CreditBalanceEventListenerTest extends ContextTest {

	private static final long SIGNUP_BALANCE = 3L;

	private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

	@Autowired
	private ApplicationEventPublisher eventPublisher;

	@Autowired
	private UserWriter userWriter;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CreditBalanceRepository creditBalanceRepository;

	@Autowired
	private CreditHistoryRepository creditHistoryRepository;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private ApplicationEvents events;

	@BeforeEach
	void clean() {
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification({"credit-043", "credit-046"})
	@DisplayName("사용자 등록 사실을 받으면 그 사용자의 잔고를 가입 지급을 반영한 3 으로 연다")
	void 등록_사실을_받으면_잔고를_3으로_연다() {
		Long user = CreditFixture.newUserId();

		eventPublisher.publishEvent(new UserRegistered(user));

		assertThat(creditBalanceRepository.findByUserId(user))
			.hasValueSatisfying(row -> assertThat(row.getBalance()).isEqualTo(SIGNUP_BALANCE));
	}

	@Test
	@Verification("credit-024")
	@DisplayName("등록 트랜잭션이 되돌려지면 잔고 행도 남지 않는다 — 같은 트랜잭션에서 연다")
	void 등록_트랜잭션이_되돌려지면_잔고_행도_남지_않는다() {
		Long user = CreditFixture.newUserId();
		TransactionTemplate rolledBack = new TransactionTemplate(transactionManager);

		rolledBack.executeWithoutResult(status -> {
			eventPublisher.publishEvent(new UserRegistered(user));
			status.setRollbackOnly();
		});

		assertThat(creditBalanceRepository.findByUserId(user)).isEmpty();
	}

	@Test
	@Verification("credit-045")
	@DisplayName("등록이 되돌려지면 가입 지급의 잔고와 지급 이력도 남지 않는다")
	void 등록이_되돌려지면_가입_지급도_남지_않는다() {
		TransactionTemplate rolledBack = new TransactionTemplate(transactionManager);

		rolledBack.executeWithoutResult(status -> {
			userWriter.insert(AnonymousKeyFixture.unique("credit-signup-rollback"), NicknameFixture.unique());
			status.setRollbackOnly();
		});

		assertThat(userRepository.count()).isZero();
		assertThat(creditBalanceRepository.count()).isZero();
		assertThat(creditHistoryRepository.count()).isZero();
	}

	@Test
	@Verification({"credit-043", "credit-046"})
	@DisplayName("사용자가 등록되면 잔고 3 인 잔고 행이 함께 생긴다 — 인증이 알리고 횟수권이 연다")
	void 사용자가_등록되면_잔고_3인_잔고_행이_함께_생긴다() {
		AuthUser registered = userWriter.insert(AnonymousKeyFixture.unique("credit-open"), NicknameFixture.unique());

		Optional<CreditBalanceEntity> balance = creditBalanceRepository.findByUserId(registered.id());

		assertThat(balance).hasValueSatisfying(row -> assertThat(row.getBalance()).isEqualTo(SIGNUP_BALANCE));
	}

	@Test
	@Verification({"credit-048", "credit-049"})
	@DisplayName("가입 지급은 지급 종류 가입 · 지급 전 0 · 지급 후 3 · 운영자 없음인 지급 이력 하나를 남긴다")
	void 가입_지급은_지급_이력_하나를_남긴다() {
		AuthUser registered = userWriter.insert(AnonymousKeyFixture.unique("credit-signup"), NicknameFixture.unique());

		List<CreditHistoryEntity> histories = creditHistoryRepository.findAllByUserId(registered.id());

		assertThat(histories).singleElement().satisfies(history -> assertThat(history)
			.extracting(CreditHistoryEntity::getGrantType, CreditHistoryEntity::getBeforeBalance,
				CreditHistoryEntity::getAfterBalance, CreditHistoryEntity::getAdminAccountId)
			.containsExactly(CreditGrantType.SIGNUP, 0L, SIGNUP_BALANCE, null));
	}

	@Test
	@Verification("credit-048")
	@DisplayName("가입 지급 이력의 주문 식별자 자리에는 서버가 만든 가입 지급 식별자가 담긴다")
	void 가입_지급_이력에는_가입_지급_식별자가_담긴다() {
		Long user = CreditFixture.newUserId();

		eventPublisher.publishEvent(new UserRegistered(user));

		assertThat(creditHistoryRepository.findAllByUserId(user)).singleElement()
			.extracting(CreditHistoryEntity::getOrderId).asString()
			.startsWith(CreditBalanceEventListener.SIGNUP_GRANT_ID_PREFIX)
			.hasSizeLessThanOrEqualTo(64);
	}

	@Test
	@Verification("credit-054")
	@DisplayName("가입 지급 식별자는 앞머리만으로 주문 식별자 · 수동 지급 식별자와 구분된다")
	void 가입_지급_식별자는_앞머리로_구분된다() {
		Long user = CreditFixture.newUserId();

		eventPublisher.publishEvent(new UserRegistered(user));

		String signupGrantId = creditHistoryRepository.findAllByUserId(user).getFirst().getOrderId();
		assertThat(signupGrantId).startsWith("signup-grant-").doesNotStartWith("admin-grant-")
			.doesNotMatch(UUID_PATTERN);
	}

	@Test
	@Verification("credit-054")
	@DisplayName("가입 지급 식별자는 사용자마다 다르다")
	void 가입_지급_식별자는_사용자마다_다르다() {
		Long first = CreditFixture.newUserId();
		Long second = CreditFixture.newUserId();

		eventPublisher.publishEvent(new UserRegistered(first));
		eventPublisher.publishEvent(new UserRegistered(second));

		assertThat(creditHistoryRepository.findAll()).extracting(CreditHistoryEntity::getOrderId)
			.hasSize(2).doesNotHaveDuplicates();
	}

	@Test
	@Verification("credit-047")
	@DisplayName("삭제 상태에서 다시 활성이 된 사용자는 가입 지급을 받지 않아 잔고와 지급 이력이 그대로다")
	void 다시_활성이_되어도_가입_지급을_받지_않는다() {
		String key = AnonymousKeyFixture.unique("credit-reactivate");
		AuthUser registered = userWriter.insert(key, NicknameFixture.unique());
		jdbcTemplate.update("update users set status = 'DELETED' where id = ?", registered.id());
		events.clear();

		boolean reactivated = userWriter.reactivate(key);

		assertThat(reactivated).isTrue();
		assertThat(events.stream(UserRegistered.class)).isEmpty();
		assertThat(creditBalanceRepository.findByUserId(registered.id()))
			.hasValueSatisfying(row -> assertThat(row.getBalance()).isEqualTo(SIGNUP_BALANCE));
		assertThat(creditHistoryRepository.findAllByUserId(registered.id())).hasSize(1);
	}

	@Test
	@Verification("credit-012")
	@DisplayName("등록된 사용자마다 잔고 행은 하나다")
	void 등록된_사용자마다_잔고_행은_하나다() {
		AuthUser first = userWriter.insert(AnonymousKeyFixture.unique("credit-open-a"), NicknameFixture.unique());
		AuthUser second = userWriter.insert(AnonymousKeyFixture.unique("credit-open-b"), NicknameFixture.unique());

		assertThat(creditBalanceRepository.findAll()).extracting(CreditBalanceEntity::getUserId)
			.containsExactlyInAnyOrder(first.id(), second.id());
	}
}
