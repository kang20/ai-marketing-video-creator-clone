package kang20.ytcreator.domain.entitlement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.entitlement.model.EntitlementStatus;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntitlementQueryServiceTest {

	private static final Long USER_ID = 42L;

	private static final UserContext USER = new UserContext(USER_ID);

	private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 7, 0, 0);

	private final EntitlementSubscriptionChecker subscriptionChecker = mock();

	private final EntitlementCreditCounter creditCounter = mock();

	private final EntitlementQueryService queryService = new EntitlementQueryService(subscriptionChecker, creditCounter);

	@Test
	@Verification("entitlement-037")
	@DisplayName("이용권 조회는 횟수권 잔고 · 기간권 상태 · 작업을 열 수 있는지를 답한다")
	void 이용권_조회의_항목() {
		given(SubscriptionAccess.none(), 2L);

		EntitlementStatus status = queryService.find(USER);

		assertThat(status.credits()).isEqualTo(2L);
		assertThat(status.subscription().standing()).isEqualTo(SubscriptionAccess.Standing.NONE);
		assertThat(status.usable()).isTrue();
	}

	@Test
	@Verification("entitlement-038")
	@DisplayName("기간권이 살아 있으면 횟수권 잔고가 0 이어도 열 수 있고 만료 시각을 담는다")
	void 기간권이_살아_있으면_열_수_있다() {
		given(SubscriptionAccess.alive(), 0L);

		EntitlementStatus status = queryService.find(USER);

		assertThat(status.usable()).isTrue();
		assertThat(status.subscriptionExpiresAt()).isEqualTo(EXPIRES_AT);
	}

	@Test
	@Verification("entitlement-039")
	@DisplayName("기간권이 상태 미확인이면 횟수권이 있어도 열 수 없고 만료 시각과 주문 식별자를 담는다")
	void 상태_미확인이면_열_수_없다() {
		given(SubscriptionAccess.stale("order-stale"), 3L);

		EntitlementStatus status = queryService.find(USER);

		assertThat(status.usable()).isFalse();
		assertThat(status.subscriptionExpiresAt()).isEqualTo(EXPIRES_AT);
		assertThat(status.subscription().orderId()).isEqualTo("order-stale");
	}

	@Test
	@Verification("entitlement-040")
	@DisplayName("기간권이 없고 횟수권 잔고가 1 이상이면 열 수 있다")
	void 횟수권이_있으면_열_수_있다() {
		given(SubscriptionAccess.none(), 1L);

		assertThat(queryService.find(USER).usable()).isTrue();
	}

	@Test
	@Verification("entitlement-041")
	@DisplayName("기간권이 없고 횟수권 잔고가 0 이면 열 수 없고 만료 시각도 없다")
	void 둘_다_없으면_열_수_없다() {
		given(SubscriptionAccess.none(), 0L);

		EntitlementStatus status = queryService.find(USER);

		assertThat(status.usable()).isFalse();
		assertThat(status.subscriptionExpiresAt()).isNull();
		verify(subscriptionChecker, never()).expiresAt(anyLong());
	}

	@Test
	@Verification("entitlement-042")
	@DisplayName("조회는 잔고를 차감하거나 늘리지 않는다")
	void 조회는_잔고를_바꾸지_않는다() {
		given(SubscriptionAccess.none(), 1L);

		queryService.find(USER);

		verify(creditCounter, never()).decrement(anyLong());
		verify(creditCounter, never()).increment(anyLong());
	}

	private void given(SubscriptionAccess access, long credits) {
		when(subscriptionChecker.check(USER_ID)).thenReturn(access);
		when(subscriptionChecker.expiresAt(USER_ID)).thenReturn(Optional.of(EXPIRES_AT));
		when(creditCounter.balance(USER_ID)).thenReturn(credits);
	}
}
