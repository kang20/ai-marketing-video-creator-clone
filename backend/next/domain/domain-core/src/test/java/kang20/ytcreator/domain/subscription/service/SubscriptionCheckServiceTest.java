package kang20.ytcreator.domain.subscription.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.domain.subscription.SubscriptionFixture;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class SubscriptionCheckServiceTest extends SubscriptionServiceTestSupport {

	@Autowired
	private SubscriptionCheckService checkService;

	@Test
	@Verification("subscription-051")
	@DisplayName("S13 — 구독 이력이 없으면(null) 닫힌다")
	void 계약이_없으면_살아_있지_않다() {
		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access.isAlive()).isFalse();
	}

	@Test
	@Verification("subscription-051")
	@DisplayName("S14 — 구독 이력이 없으면(null) 미확인이 아니다")
	void 계약이_없으면_미확인이_아니다() {
		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access.isStale()).isFalse();
	}

	@Test
	@Verification("subscription-047")
	@DisplayName("만료 완충 안의 활성 계약이면 기간권이 살아 있다")
	void 완충_안의_활성_계약은_살아_있다() {
		SubscriptionFixture.open(subscriptionRepository, user.userId(), SubscriptionFixture.orderId("alive"),
			LocalDateTime.now().minusDays(1));

		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access).isEqualTo(SubscriptionAccess.alive());
	}

	@Test
	@Verification("subscription-048")
	@DisplayName("만료 완충을 넘긴 활성 계약이면 상태 미확인이고 그 계약의 주문 식별자를 함께 답한다")
	void 완충을_넘긴_활성_계약은_미확인이다() {
		String stale = SubscriptionFixture.orderId("stale");
		SubscriptionFixture.open(subscriptionRepository, user.userId(), stale, LocalDateTime.now().minusDays(4));

		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access).isEqualTo(SubscriptionAccess.stale(stale));
	}

	@Test
	@Verification("entitlement-038")
	@DisplayName("만료 시각 조회는 그 사용자의 가장 최근 계약의 만료 시각을 답한다")
	void 만료_시각은_최근_계약의_것이다() {
		SubscriptionFixture.open(subscriptionRepository, user.userId(), SubscriptionFixture.orderId("old"), FIRST);
		SubscriptionFixture.open(subscriptionRepository, user.userId(), SubscriptionFixture.orderId("new"), LATER_EXPIRY);

		assertThat(checkService.expiresAt(user.userId())).contains(LATER_EXPIRY);
	}

	@Test
	@Verification("entitlement-041")
	@DisplayName("계약이 없는 사용자의 만료 시각은 없다")
	void 계약이_없으면_만료_시각이_없다() {
		assertThat(checkService.expiresAt(user.userId())).isEmpty();
	}

	@Test
	@Verification("subscription-049")
	@DisplayName("결제 실패 유예 계약이면 만료 시각과 무관하게 기간권이 살아 있다")
	void 결제_실패_유예는_살아_있다() {
		SubscriptionFixture.openWith(subscriptionRepository, user.userId(), SubscriptionFixture.orderId("grace"),
			SubscriptionStatus.IN_GRACE_PERIOD, LocalDateTime.now().minusYears(1));

		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access).isEqualTo(SubscriptionAccess.alive());
	}

	@Test
	@Verification("subscription-050")
	@DisplayName("만료된 계약이면 기간권이 살아 있지 않고 상태 미확인도 아니다")
	void 만료된_계약은_살아_있지_않다() {
		SubscriptionFixture.openWith(subscriptionRepository, user.userId(), SubscriptionFixture.orderId("expired"),
			SubscriptionStatus.EXPIRED, LocalDateTime.now().plusDays(10));

		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access).isEqualTo(SubscriptionAccess.none());
	}

	@Test
	@Verification("subscription-052")
	@DisplayName("기간권은 그 사용자의 가장 최근 계약으로 판정한다")
	void 가장_최근_계약으로_판정한다() {
		SubscriptionFixture.open(subscriptionRepository, user.userId(), SubscriptionFixture.orderId("older"),
			LocalDateTime.now().plusDays(20));
		SubscriptionFixture.openWith(subscriptionRepository, user.userId(), SubscriptionFixture.orderId("newer"),
			SubscriptionStatus.EXPIRED, LocalDateTime.now().plusDays(20));

		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access).isEqualTo(SubscriptionAccess.none());
	}

	@Test
	@Verification("subscription-052")
	@DisplayName("다른 사용자의 계약으로는 판정하지 않는다")
	void 다른_사용자의_계약은_보지_않는다() {
		SubscriptionFixture.open(subscriptionRepository, SubscriptionFixture.newUserId(),
			SubscriptionFixture.orderId("others"), LocalDateTime.now().plusDays(20));

		SubscriptionAccess access = checkService.check(user.userId());

		assertThat(access).isEqualTo(SubscriptionAccess.none());
	}

	@Test
	@Verification("subscription-055")
	@DisplayName("SubscriptionCheckService.check 는 기본 전파다 — 이용 예약 트랜잭션에 참여한다")
	void check_는_기본_전파다() throws Exception {
		Method check = SubscriptionCheckService.class.getDeclaredMethod("check", Long.class);

		Transactional transactional = check.getAnnotation(Transactional.class);

		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}
}
