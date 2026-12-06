package kang20.ytcreator.domain.credit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryEntity;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class CreditServiceTest extends ContextTest {

	@Autowired
	private CreditService creditService;

	@Autowired
	private CreditBalanceRepository creditBalanceRepository;

	@Autowired
	private CreditHistoryRepository creditHistoryRepository;

	private Long user;

	@BeforeEach
	void clean() {
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		user = CreditFixture.newUserId();
		CreditFixture.openBalance(creditBalanceRepository, user);
	}

	@Test
	@Verification("credit-021")
	@DisplayName("횟수권은 CREDIT 지급을 맡는다")
	void 횟수권은_CREDIT_을_맡는다() {
		ProductType supported = creditService.supportedType();

		assertThat(supported).isEqualTo(ProductType.CREDIT);
	}

	@Test
	@Verification("credit-001")
	@DisplayName("횟수권 지급은 그 사용자의 잔고를 1 올린다")
	void 지급은_잔고를_1_올린다() {
		creditService.grant(user, CreditFixture.orderId("first"));

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("credit-049")
	@DisplayName("주문 지급의 지급 이력은 지급 종류 주문으로 남고 운영자가 없다")
	void 주문_지급_이력은_지급_종류_주문으로_남는다() {
		String orderId = CreditFixture.orderId("grant-type");

		creditService.grant(user, orderId);

		assertThat(creditHistoryRepository.findByOrderId(orderId)).hasValueSatisfying(history -> assertThat(history)
			.extracting(CreditHistoryEntity::getGrantType, CreditHistoryEntity::getAdminAccountId)
			.containsExactly(CreditGrantType.ORDER, null));
	}

	@Test
	@Verification("credit-002")
	@DisplayName("다른 주문으로 또 지급하면 주문마다 1씩 오른다")
	void 다른_주문마다_1씩_오른다() {
		creditService.grant(user, CreditFixture.orderId("one"));
		creditService.grant(user, CreditFixture.orderId("two"));

		creditService.grant(user, CreditFixture.orderId("three"));

		assertThat(balanceOf(user)).isEqualTo(3L);
	}

	@Test
	@Verification("credit-011")
	@DisplayName("잔량은 사용자당 한 행이고 서로 섞이지 않는다")
	void 사용자별_분리() {
		Long other = CreditFixture.newUserId();
		CreditFixture.openBalance(creditBalanceRepository, other);

		creditService.grant(user, CreditFixture.orderId("mine-a"));
		creditService.grant(user, CreditFixture.orderId("mine-b"));
		creditService.grant(other, CreditFixture.orderId("theirs"));

		assertThat(creditBalanceRepository.findAll()).hasSize(2);
		assertThat(balanceOf(user)).isEqualTo(2L);
		assertThat(balanceOf(other)).isEqualTo(1L);
	}

	@Test
	@Verification("credit-014")
	@DisplayName("지급할 때마다 지급 이력을 하나 남긴다")
	void 지급마다_이력을_하나_남긴다() {
		creditService.grant(user, CreditFixture.orderId("history-a"));

		creditService.grant(user, CreditFixture.orderId("history-b"));

		assertThat(creditHistoryRepository.findAllByUserId(user)).hasSize(2);
	}

	@Test
	@Verification("credit-042")
	@DisplayName("주문 지급의 지급 이력에는 지급한 운영자가 없다")
	void 주문_지급_이력에는_운영자가_없다() {
		String orderId = CreditFixture.orderId("no-admin");

		creditService.grant(user, orderId);

		assertThat(creditHistoryRepository.findByOrderId(orderId)).hasValueSatisfying(history ->
			assertThat(history.getAdminAccountId()).isNull());
	}

	@Test
	@Verification("credit-015")
	@DisplayName("지급 이력에는 사용자 식별자 · 주문 식별자 · 지급 전 잔고 · 지급 후 잔고 · 지급 시각이 담긴다")
	void 지급_이력의_내용() {
		String orderId = CreditFixture.orderId("content");

		creditService.grant(user, orderId);

		assertThat(creditHistoryRepository.findByOrderId(orderId)).hasValueSatisfying(history -> {
			assertThat(history)
				.extracting(CreditHistoryEntity::getUserId, CreditHistoryEntity::getOrderId,
					CreditHistoryEntity::getBeforeBalance, CreditHistoryEntity::getAfterBalance)
				.containsExactly(user, orderId, 0L, 1L);
			assertThat(history.getCreatedAt()).isNotNull();
		});
	}

	@Test
	@Verification("credit-017")
	@DisplayName("지급 전 잔고는 지급 직전의 잔고이고, 지급 후 잔고는 지급을 반영한 잔고다")
	void 지급_전후_잔고() {
		creditService.grant(user, CreditFixture.orderId("before-a"));
		String second = CreditFixture.orderId("before-b");

		creditService.grant(user, second);

		assertThat(creditHistoryRepository.findByOrderId(second)).hasValueSatisfying(history -> assertThat(history)
			.extracting(CreditHistoryEntity::getBeforeBalance, CreditHistoryEntity::getAfterBalance)
			.containsExactly(1L, 2L));
	}

	@Test
	@Verification("credit-017")
	@DisplayName("마지막 지급 이력의 지급 후 잔고는 지금 잔고와 같다")
	void 마지막_지급_후_잔고는_지금_잔고다() {
		creditService.grant(user, CreditFixture.orderId("last-a"));
		String last = CreditFixture.orderId("last-b");

		creditService.grant(user, last);

		assertThat(creditHistoryRepository.findByOrderId(last))
			.hasValueSatisfying(history -> assertThat(history.getAfterBalance()).isEqualTo(balanceOf(user)));
	}

	@Test
	@Verification("credit-018")
	@DisplayName("같은 주문의 지급이 다시 오면 실패한다")
	void 같은_주문의_재지급은_실패한다() {
		String orderId = CreditFixture.orderId("replay");
		creditService.grant(user, orderId);

		ThrowingCallable again = () -> creditService.grant(user, orderId);

		assertThatThrownBy(again).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("credit-018")
	@DisplayName("같은 주문의 재지급은 잔고를 올리지 않는다")
	void 같은_주문의_재지급은_잔고를_올리지_않는다() {
		String orderId = CreditFixture.orderId("replay-balance");
		creditService.grant(user, orderId);

		failQuietly(() -> creditService.grant(user, orderId));

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("credit-018")
	@DisplayName("같은 주문의 재지급은 지급 이력을 더 남기지 않는다")
	void 같은_주문의_재지급은_이력을_남기지_않는다() {
		String orderId = CreditFixture.orderId("replay-history");
		creditService.grant(user, orderId);

		failQuietly(() -> creditService.grant(user, orderId));

		assertThat(creditHistoryRepository.findAllByUserId(user)).hasSize(1);
	}

	@Test
	@Verification("credit-019")
	@DisplayName("다른 사용자가 같은 주문으로 지급받으려 해도 실패한다")
	void 다른_사용자의_같은_주문도_실패한다() {
		Long other = CreditFixture.newUserId();
		CreditFixture.openBalance(creditBalanceRepository, other);
		String orderId = CreditFixture.orderId("replay-other");
		creditService.grant(user, orderId);

		failQuietly(() -> creditService.grant(other, orderId));

		assertThat(balanceOf(other)).isZero();
	}

	@Test
	@Verification("credit-027")
	@DisplayName("잔고 행이 없는 사용자에게는 지급하지 못한다")
	void 잔고_행이_없으면_지급하지_못한다() {
		Long unregistered = CreditFixture.newUserId();

		ThrowingCallable grant = () -> creditService.grant(unregistered, CreditFixture.orderId("no-row"));

		assertThatThrownBy(grant).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("credit-032")
	@DisplayName("잔고 행이 없어 실패하면 지급 이력도 남지 않는다")
	void 잔고_행이_없으면_이력도_남지_않는다() {
		Long unregistered = CreditFixture.newUserId();
		String orderId = CreditFixture.orderId("no-row-history");

		failQuietly(() -> creditService.grant(unregistered, orderId));

		assertThat(creditHistoryRepository.findByOrderId(orderId)).isEmpty();
	}

	@Test
	@Verification("credit-037")
	@DisplayName("잔고 행이 없어 실패한 메시지에 주문 식별자 원문이 실리지 않는다")
	void 실패_메시지에_주문_식별자_원문이_없다() {
		Long unregistered = CreditFixture.newUserId();
		String orderId = CreditFixture.orderId("no-row-message");

		ThrowingCallable grant = () -> creditService.grant(unregistered, orderId);

		assertThatThrownBy(grant).hasMessageNotContaining(orderId);
	}

	@Test
	@Verification("credit-026")
	@DisplayName("지급은 잔고 행을 새로 만들지 않는다 — 등록 때 연 행 하나뿐이다")
	void 지급은_잔고_행을_만들지_않는다() {
		creditService.grant(user, CreditFixture.orderId("same-row"));

		List<CreditBalanceEntity> rows = creditBalanceRepository.findAll();

		assertThat(rows).singleElement().extracting(CreditBalanceEntity::getUserId).isEqualTo(user);
	}

	private Long balanceOf(Long userId) {
		return creditBalanceRepository.findByUserId(userId).orElseThrow().getBalance();
	}

	private static void failQuietly(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(RuntimeException.class);
	}
}
