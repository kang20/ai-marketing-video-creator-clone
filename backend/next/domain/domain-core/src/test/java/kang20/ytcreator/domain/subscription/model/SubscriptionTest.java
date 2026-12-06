package kang20.ytcreator.domain.subscription.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class SubscriptionTest {

	private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 5, 6, 0, 0, 0);

	private static final LocalDateTime BUFFER_EDGE = EXPIRES_AT.plusDays(3);

	@Test
	@Verification("subscription-047")
	@DisplayName("S13 — ACTIVE 는 만료+3일 정각까지 열리고 1초만 지나도 닫힌다")
	void 활성은_완충_정각까지_살아_있다() {
		Subscription active = of(SubscriptionStatus.ACTIVE);

		assertThat(List.of(active.isAlive(BUFFER_EDGE), active.isAlive(BUFFER_EDGE.plusSeconds(1))))
			.containsExactly(true, false);
	}

	@Test
	@Verification("subscription-047")
	@DisplayName("활성은 만료 정각에도 살아 있다")
	void 활성은_만료_정각에도_살아_있다() {
		Subscription active = of(SubscriptionStatus.ACTIVE);

		boolean alive = active.isAlive(EXPIRES_AT);

		assertThat(alive).isTrue();
	}

	@Test
	@Verification("subscription-047")
	@DisplayName("S13 — 완충은 정확히 3일이다 — 2일 뒤는 열려 있고 4일 뒤는 닫혀 있다")
	void 완충은_정확히_3일이다() {
		Subscription active = of(SubscriptionStatus.ACTIVE);

		assertThat(List.of(active.isAlive(EXPIRES_AT.plusDays(2)), active.isAlive(EXPIRES_AT.plusDays(4))))
			.containsExactly(true, false);
	}

	@Test
	@Verification("subscription-049")
	@DisplayName("S13 — IN_GRACE_PERIOD 는 만료가 한참 지나도 열린다")
	void 결제_실패_유예는_만료와_무관하게_살아_있다() {
		Subscription grace = of(SubscriptionStatus.IN_GRACE_PERIOD);

		boolean alive = grace.isAlive(BUFFER_EDGE.plusYears(1));

		assertThat(alive).isTrue();
	}

	@ParameterizedTest(name = "{0} 은 만료 전이라도 닫힌다")
	@EnumSource(value = SubscriptionStatus.class, names = {"ON_HOLD", "PAUSED", "EXPIRED", "REVOKED"})
	@Verification("subscription-050")
	@DisplayName("S13 — ON_HOLD·PAUSED·EXPIRED·REVOKED 는 만료 전이라도 닫힌다")
	void 닫히는_상태는_만료_전에도_살아_있지_않다(SubscriptionStatus status) {
		Subscription subscription = of(status);

		boolean alive = subscription.isAlive(EXPIRES_AT.minusDays(10));

		assertThat(alive).isFalse();
	}

	@Test
	@Verification("subscription-034")
	@DisplayName("S14 — ACTIVE 는 만료+3일 정각까지 미확인이 아니고, 1초 지나면 미확인이다")
	void 활성은_완충을_넘기면_미확인이다() {
		Subscription active = of(SubscriptionStatus.ACTIVE);

		assertThat(List.of(active.isStale(BUFFER_EDGE), active.isStale(BUFFER_EDGE.plusSeconds(1))))
			.containsExactly(false, true);
	}

	@ParameterizedTest(name = "{0} 은 완충을 넘겨도 미확인이 아니다")
	@EnumSource(value = SubscriptionStatus.class,
		names = {"EXPIRED", "REVOKED", "ON_HOLD", "PAUSED", "IN_GRACE_PERIOD"})
	@Verification("subscription-035")
	@DisplayName("S14 — ACTIVE 가 아닌 상태는 미확인이 아니다 — 웹훅으로 확인된 상태다")
	void 활성이_아니면_미확인이_아니다(SubscriptionStatus status) {
		Subscription subscription = of(status);

		boolean stale = subscription.isStale(BUFFER_EDGE.plusYears(1));

		assertThat(stale).isFalse();
	}

	@Test
	@Verification("subscription-036")
	@DisplayName("S14 — 추정 만료든 덮인 만료든 판정이 같다 — 만료값의 출처로 분기하지 않는다")
	void 만료값의_출처로_가르지_않는다() {
		Subscription estimated = of(SubscriptionStatus.ACTIVE);
		Subscription confirmed = new Subscription(7001L, "order-confirmed", SubscriptionStatus.ACTIVE, EXPIRES_AT);
		LocalDateTime afterBuffer = BUFFER_EDGE.plusSeconds(1);

		assertThat(List.of(estimated.isStale(afterBuffer), estimated.isAlive(afterBuffer)))
			.containsExactly(confirmed.isStale(afterBuffer), confirmed.isAlive(afterBuffer));
	}

	@ParameterizedTest(name = "{0} — 경계 근처 어디서도 열림과 미확인이 동시에 성립하지 않는다")
	@EnumSource(SubscriptionStatus.class)
	@Verification("subscription-053")
	@DisplayName("S15 — accessible 과 stale 이 동시에 참인 구간이 없다")
	void 살아_있음과_미확인은_함께_참이_아니다(SubscriptionStatus status) {
		Subscription subscription = of(status);

		List<Boolean> both = boundaryNeighbourhood().stream()
			.map(now -> subscription.isAlive(now) && subscription.isStale(now))
			.toList();

		assertThat(both).containsOnly(false);
	}

	@ParameterizedTest(name = "경계 {0}초 근방")
	@ValueSource(longs = {-86400, -1, 0, 1, 86400})
	@Verification("subscription-053")
	@DisplayName("S15 — ACTIVE 에서 accessible 과 stale 은 정확히 상보다")
	void 활성에서는_정확히_반대다(long secondsFromEdge) {
		Subscription active = of(SubscriptionStatus.ACTIVE);
		LocalDateTime now = BUFFER_EDGE.plusSeconds(secondsFromEdge);

		boolean alive = active.isAlive(now);

		assertThat(alive).isNotEqualTo(active.isStale(now));
	}

	@Nested
	@DisplayName("게이트는 상태를 갖지 않는다")
	class 상태를_갖지_않는다 {

		@Test
		@Verification("subscription-058")
		@DisplayName("같은 입력에 항상 같은 답 — 호출 순서가 결과를 바꾸지 않는다")
		void 같은_입력에_같은_답() {
			Subscription active = of(SubscriptionStatus.ACTIVE);
			boolean first = active.isAlive(BUFFER_EDGE);
			active.isStale(BUFFER_EDGE.plusSeconds(1));

			boolean again = active.isAlive(BUFFER_EDGE);

			assertThat(again).isEqualTo(first);
		}
	}

	private static Subscription of(SubscriptionStatus status) {
		return new Subscription(7001L, "order-fixture", status, EXPIRES_AT);
	}

	private static List<LocalDateTime> boundaryNeighbourhood() {
		return List.of(
			EXPIRES_AT.minusDays(1), EXPIRES_AT, EXPIRES_AT.plusSeconds(1),
			BUFFER_EDGE.minusSeconds(1), BUFFER_EDGE, BUFFER_EDGE.plusSeconds(1),
			BUFFER_EDGE.plusDays(30));
	}
}
