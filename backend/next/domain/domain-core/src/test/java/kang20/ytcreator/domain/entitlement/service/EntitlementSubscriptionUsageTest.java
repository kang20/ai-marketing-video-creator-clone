package kang20.ytcreator.domain.entitlement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.domain.entitlement.EntitlementFixture;
import kang20.ytcreator.domain.entitlement.model.StaleSubscription;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageEntity;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class EntitlementSubscriptionUsageTest extends ContextTest {

	@Autowired
	private EntitlementUsageService usageService;

	@Autowired
	private EntitlementUsageRepository usageRepository;

	@Autowired
	private CreditBalanceRepository creditBalanceRepository;

	@Autowired
	private CreditHistoryRepository creditHistoryRepository;

	@MockitoBean
	private EntitlementSubscriptionChecker subscriptionChecker;

	private Long user;

	private Long usageKey;

	@BeforeEach
	void clean() {
		usageRepository.deleteAll();
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		user = CreditFixture.newUserId();
		CreditFixture.openBalance(creditBalanceRepository, user);
		usageKey = EntitlementFixture.newUsageKey();
	}

	@Test
	@Verification("entitlement-010")
	@DisplayName("기간권이 살아 있으면 횟수권을 차감하지 않고 기간권으로 이용한다")
	void 기간권이_있으면_횟수권을_차감하지_않는다() {
		chargeCredit(1L);
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.alive());

		usageService.reserve(user, usageKey);

		assertThat(balanceOf(user)).isEqualTo(1L);
		assertThat(usageOf(usageKey).getProductType()).isEqualTo(ProductType.SUBSCRIPTION);
	}

	@Test
	@Verification("entitlement-010")
	@DisplayName("기간권이 살아 있으면 횟수권 잔고가 0 이어도 이용한다")
	void 기간권이_있으면_잔고가_0이어도_이용한다() {
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.alive());

		usageService.reserve(user, usageKey);

		assertThat(usageRepository.findByUsageKey(usageKey)).isPresent();
	}

	@Test
	@Verification("entitlement-014")
	@DisplayName("기간권이 없으면 횟수권 하나를 예약한다")
	void 기간권이_없으면_횟수권을_예약한다() {
		chargeCredit(1L);
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.none());

		usageService.reserve(user, usageKey);

		assertThat(usageOf(usageKey).getProductType()).isEqualTo(ProductType.CREDIT);
	}

	@Test
	@Verification("entitlement-015")
	@DisplayName("기간권 판정이 오류로 끝나면 이용은 실패한다")
	void 판정_오류면_이용은_실패한다() {
		chargeCredit(1L);
		when(subscriptionChecker.check(user)).thenThrow(new IllegalStateException("기간권 조회 장애"));

		ThrowingCallable reserve = () -> usageService.reserve(user, usageKey);

		assertThatThrownBy(reserve).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("entitlement-015")
	@DisplayName("기간권 판정이 오류로 끝나면 횟수권을 차감하지 않는다")
	void 판정_오류면_횟수권을_차감하지_않는다() {
		chargeCredit(1L);
		when(subscriptionChecker.check(user)).thenThrow(new IllegalStateException("기간권 조회 장애"));

		assertThatThrownBy(() -> usageService.reserve(user, usageKey)).isInstanceOf(IllegalStateException.class);

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("entitlement-011")
	@DisplayName("기간권이 상태 미확인이면 횟수권이 있어도 PAY_007 로 거부한다")
	void 상태_미확인이면_거부한다() {
		chargeCredit(1L);
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.stale("sub-stale-order"));

		ThrowingCallable reserve = () -> usageService.reserve(user, usageKey);

		assertThatThrownBy(reserve)
			.isInstanceOf(CoreException.class)
			.extracting(thrown -> ((CoreException) thrown).getErrorType())
			.isEqualTo(ErrorType.ENTITLEMENT_SUBSCRIPTION_STALE);
	}

	@Test
	@Verification("entitlement-013")
	@DisplayName("상태 미확인 거부 응답에는 그 계약의 주문 식별자를 담는다")
	void 상태_미확인_거부에는_주문_식별자가_담긴다() {
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.stale("sub-stale-order"));

		ThrowingCallable reserve = () -> usageService.reserve(user, usageKey);

		assertThatThrownBy(reserve)
			.extracting(thrown -> ((CoreException) thrown).getData())
			.isEqualTo(new StaleSubscription("sub-stale-order"));
	}

	@Test
	@Verification("entitlement-036")
	@DisplayName("상태 미확인 거부의 예외 메시지에 주문 식별자 원문이 실리지 않는다")
	void 상태_미확인_거부_메시지에_주문_식별자가_없다() {
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.stale("sub-stale-order"));

		ThrowingCallable reserve = () -> usageService.reserve(user, usageKey);

		assertThatThrownBy(reserve).hasMessageNotContaining("sub-stale-order");
	}

	@Test
	@Verification("entitlement-012")
	@DisplayName("기간권이 상태 미확인이면 횟수권을 차감하지 않는다")
	void 상태_미확인이면_횟수권을_차감하지_않는다() {
		chargeCredit(1L);
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.stale("sub-stale-order"));

		assertThatThrownBy(() -> usageService.reserve(user, usageKey)).isInstanceOf(CoreException.class);

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("entitlement-012")
	@DisplayName("기간권이 상태 미확인이면 이용 기록을 남기지 않는다")
	void 상태_미확인이면_기록을_남기지_않는다() {
		chargeCredit(1L);
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.stale("sub-stale-order"));

		assertThatThrownBy(() -> usageService.reserve(user, usageKey)).isInstanceOf(CoreException.class);

		assertThat(usageRepository.findByUsageKey(usageKey)).isEmpty();
	}
	@Test
	@Verification("entitlement-019")
	@DisplayName("기간권 이용을 확정하면 이용 기록의 상태만 확정으로 바뀐다")
	void 기간권_이용_확정은_상태만_바꾼다() {
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.alive());
		usageService.reserve(user, usageKey);

		usageService.confirm(usageKey);

		assertThat(usageOf(usageKey).getState()).isEqualTo(UsageState.CONFIRMED);
		assertThat(balanceOf(user)).isZero();
	}

	@Test
	@Verification("entitlement-021")
	@DisplayName("기간권 이용을 반환하면 잔고는 바뀌지 않는다")
	void 기간권_이용_반환은_잔고를_바꾸지_않는다() {
		when(subscriptionChecker.check(user)).thenReturn(SubscriptionAccess.alive());
		usageService.reserve(user, usageKey);

		usageService.release(usageKey);

		assertThat(usageOf(usageKey).getState()).isEqualTo(UsageState.RELEASED);
		assertThat(balanceOf(user)).isZero();
	}

	private void chargeCredit(Long amount) {
		var balance = creditBalanceRepository.findByUserId(user).orElseThrow();
		balance.plus(amount);
		creditBalanceRepository.save(balance);
	}

	private Long balanceOf(Long userId) {
		return creditBalanceRepository.findByUserId(userId).orElseThrow().getBalance();
	}

	private EntitlementUsageEntity usageOf(Long key) {
		return usageRepository.findByUsageKey(key).orElseThrow();
	}
}
