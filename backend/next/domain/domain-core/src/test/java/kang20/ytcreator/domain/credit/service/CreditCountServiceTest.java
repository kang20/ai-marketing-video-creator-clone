package kang20.ytcreator.domain.credit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CreditCountServiceTest extends ContextTest {

	@Autowired
	private CreditCountService creditCountService;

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
	@Verification("credit-005")
	@DisplayName("횟수권 차감은 그 사용자의 잔고를 1 줄인다")
	void 차감은_잔고를_1_줄인다() {
		charge(2L);

		creditCountService.decrement(user);

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("credit-005")
	@DisplayName("잔고가 있으면 차감에 성공한다")
	void 잔고가_있으면_차감에_성공한다() {
		charge(1L);

		boolean decremented = creditCountService.decrement(user);

		assertThat(decremented).isTrue();
	}

	@Test
	@Verification("credit-006")
	@DisplayName("잔고가 0 이면 차감하지 않고 실패한다")
	void 잔고가_0이면_차감에_실패한다() {
		boolean decremented = creditCountService.decrement(user);

		assertThat(decremented).isFalse();
	}

	@Test
	@Verification("credit-006")
	@DisplayName("차감에 실패하면 잔고는 0 그대로다")
	void 차감에_실패하면_잔고는_그대로다() {
		creditCountService.decrement(user);

		assertThat(balanceOf(user)).isZero();
	}

	@Test
	@Verification("credit-007")
	@DisplayName("횟수권 증가는 그 사용자의 잔고를 1 올린다")
	void 증가는_잔고를_1_올린다() {
		creditCountService.increment(user);

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("credit-011")
	@DisplayName("차감과 증가는 다른 사용자의 잔고를 바꾸지 않는다")
	void 다른_사용자의_잔고는_그대로다() {
		Long other = CreditFixture.newUserId();
		CreditFixture.openBalance(creditBalanceRepository, other);
		charge(1L);

		creditCountService.decrement(user);
		creditCountService.increment(user);

		assertThat(balanceOf(other)).isZero();
	}

	@Test
	@Verification("credit-027")
	@DisplayName("잔고 행이 없는 사용자는 차감하지 못한다")
	void 잔고_행이_없으면_차감하지_못한다() {
		Long unregistered = CreditFixture.newUserId();

		ThrowingCallable decrement = () -> creditCountService.decrement(unregistered);

		assertThatThrownBy(decrement).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("credit-027")
	@DisplayName("잔고 행이 없는 사용자는 증가하지 못한다")
	void 잔고_행이_없으면_증가하지_못한다() {
		Long unregistered = CreditFixture.newUserId();

		ThrowingCallable increment = () -> creditCountService.increment(unregistered);

		assertThatThrownBy(increment).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("entitlement-037")
	@DisplayName("잔고 조회는 그 사용자의 횟수권 잔고를 답하고 바꾸지 않는다")
	void 잔고_조회는_잔고를_답한다() {
		charge(3L);

		long balance = creditCountService.balance(user);

		assertThat(balance).isEqualTo(3L);
		assertThat(balanceOf(user)).isEqualTo(3L);
	}

	@Test
	@Verification("entitlement-043")
	@DisplayName("잔고 행이 없는 사용자의 잔고는 0 이다")
	void 잔고_행이_없으면_0_이다() {
		long balance = creditCountService.balance(CreditFixture.newUserId());

		assertThat(balance).isZero();
	}

	private void charge(Long amount) {
		var balance = creditBalanceRepository.findByUserId(user).orElseThrow();
		balance.plus(amount);
		creditBalanceRepository.save(balance);
	}

	private Long balanceOf(Long userId) {
		return creditBalanceRepository.findByUserId(userId).orElseThrow().getBalance();
	}
}
