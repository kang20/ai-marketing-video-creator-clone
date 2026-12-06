package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminKeyFailureLimiterTest {

	private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 13, 12, 0);

	private static final String IP = "203.0.113.7";

	private static final String OTHER_IP = "203.0.113.8";

	private static final Duration STEP = Duration.ofSeconds(5);

	private final AdminKeyFailureLimiter limiter = new AdminKeyFailureLimiter();

	@Test
	@Verification("admin-015")
	@DisplayName("1분 안의 실패가 10회까지면 막지 않는다")
	void 열_번까지는_막지_않는다() {
		LocalDateTime last = failTimes(IP, 10);

		boolean blocked = limiter.isBlocked(IP, last);

		assertThat(blocked).isFalse();
	}

	@Test
	@Verification("admin-015")
	@DisplayName("1분 안에 실패가 10회를 넘으면 그 IP 를 막는다")
	void 열한_번째_실패면_막는다() {
		LocalDateTime last = failTimes(IP, 11);

		boolean blocked = limiter.isBlocked(IP, last);

		assertThat(blocked).isTrue();
	}

	@Test
	@Verification("admin-015")
	@DisplayName("막은 IP 는 10분이 되기 직전까지 막혀 있다")
	void 십분_직전까지_막는다() {
		LocalDateTime last = failTimes(IP, 11);

		boolean blocked = limiter.isBlocked(IP, last.plusMinutes(10).minusSeconds(1));

		assertThat(blocked).isTrue();
	}

	@Test
	@Verification("admin-015")
	@DisplayName("막은 지 10분이 지나면 다시 받는다")
	void 십분이_지나면_풀린다() {
		LocalDateTime last = failTimes(IP, 11);

		boolean blocked = limiter.isBlocked(IP, last.plusMinutes(10));

		assertThat(blocked).isFalse();
	}

	@Test
	@Verification("admin-015")
	@DisplayName("1분이 지난 실패는 세지 않는다")
	void 일분이_지난_실패는_세지_않는다() {
		failTimes(IP, 10);
		LocalDateTime later = T0.plusMinutes(1).plus(STEP.multipliedBy(10));

		limiter.recordFailure(IP, later);

		assertThat(limiter.isBlocked(IP, later)).isFalse();
	}

	@Test
	@Verification("admin-015")
	@DisplayName("한 IP 를 막아도 다른 IP 는 막지 않는다")
	void 다른_IP_는_막지_않는다() {
		LocalDateTime last = failTimes(IP, 11);

		boolean blocked = limiter.isBlocked(OTHER_IP, last);

		assertThat(blocked).isFalse();
	}

	@Test
	@DisplayName("막힘이 풀린 IP 는 실패를 처음부터 다시 센다")
	void 풀린_IP_는_처음부터_센다() {
		LocalDateTime last = failTimes(IP, 11);
		LocalDateTime afterBlock = last.plusMinutes(11);
		limiter.recordFailure(OTHER_IP, afterBlock);

		limiter.recordFailure(IP, afterBlock);

		assertThat(limiter.isBlocked(IP, afterBlock)).isFalse();
	}

	@Test
	@DisplayName("다른 IP 의 실패가 기록되는 동안에도 막힌 IP 는 계속 막혀 있다")
	void 다른_IP_의_실패가_막힘을_풀지_않는다() {
		LocalDateTime last = failTimes(IP, 11);

		limiter.recordFailure(OTHER_IP, last.plusMinutes(2));

		assertThat(limiter.isBlocked(IP, last.plusMinutes(2))).isTrue();
	}

	@Test
	@DisplayName("추적하는 IP 가 상한을 넘으면 가장 오래 쓰지 않은 IP 부터 잊어 메모리가 상한 안에 머문다")
	void 추적_IP_는_상한_안에_머문다() {
		AdminKeyFailureLimiter bounded = new AdminKeyFailureLimiter(2);
		for (int i = 0; i < 11; i++) {
			bounded.recordFailure(IP, T0.plus(STEP.multipliedBy(i)));
		}
		LocalDateTime later = T0.plusMinutes(2);

		bounded.recordFailure("203.0.113.20", later);
		bounded.recordFailure("203.0.113.21", later);

		assertThat(bounded.isBlocked(IP, later)).isFalse();
	}

	@Test
	@DisplayName("상한 안이면 막힌 IP 를 잊지 않는다")
	void 상한_안이면_막힘을_유지한다() {
		AdminKeyFailureLimiter bounded = new AdminKeyFailureLimiter(3);
		for (int i = 0; i < 11; i++) {
			bounded.recordFailure(IP, T0.plus(STEP.multipliedBy(i)));
		}
		LocalDateTime later = T0.plusMinutes(2);

		bounded.recordFailure("203.0.113.20", later);
		bounded.recordFailure("203.0.113.21", later);

		assertThat(bounded.isBlocked(IP, later)).isTrue();
	}

	private LocalDateTime failTimes(String ip, int times) {
		LocalDateTime at = T0;
		for (int i = 0; i < times; i++) {
			at = T0.plus(STEP.multipliedBy(i));
			limiter.recordFailure(ip, at);
		}
		return at;
	}
}
