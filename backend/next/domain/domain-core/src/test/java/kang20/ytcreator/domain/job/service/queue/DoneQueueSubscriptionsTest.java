package kang20.ytcreator.domain.job.service.queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import kang20.ytcreator.storage.redis.RedisStreamSubscription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DoneQueueSubscriptionsTest {

	private final RedisStreamSubscription first = mock();

	private final RedisStreamSubscription second = mock();

	private final DoneQueueSubscriptions subscriptions = new DoneQueueSubscriptions(List.of(first, second));

	@Test
	@DisplayName("상품마다의 완료 큐 구독을 함께 시작하고 함께 멈춘다")
	void 구독을_함께_시작하고_멈춘다() {
		subscriptions.start();
		subscriptions.stop();

		verify(first).start();
		verify(second).start();
		verify(first).stop();
		verify(second).stop();
	}

	@Test
	@DisplayName("모든 구독이 읽고 있을 때만 실행 중이다")
	void 모두_읽을_때만_실행_중이다() {
		when(first.isRunning()).thenReturn(true);
		when(second.isRunning()).thenReturn(false);

		assertThat(subscriptions.isRunning()).isFalse();
	}

	@Test
	@DisplayName("구독할 완료 큐가 없으면 실행 중이 아니다")
	void 구독이_없으면_실행_중이_아니다() {
		assertThat(new DoneQueueSubscriptions(List.of()).isRunning()).isFalse();
	}
}
