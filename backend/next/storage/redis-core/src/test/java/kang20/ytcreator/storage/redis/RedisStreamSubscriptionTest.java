package kang20.ytcreator.storage.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;

class RedisStreamSubscriptionTest {

	private final StreamMessageListenerContainer<?, ?> container = mock();

	private final RedisStreamSubscription subscription = new RedisStreamSubscription(container);

	@Test
	@DisplayName("구독을 시작하고 멈추면 스트림 읽기도 시작하고 멈춘다")
	void 시작과_멈춤을_넘긴다() {
		subscription.start();
		subscription.stop();

		verify(container).start();
		verify(container).stop();
	}

	@Test
	@DisplayName("구독이 도는지는 스트림 읽기가 도는지로 답한다")
	void 도는지는_스트림_읽기로_답한다() {
		when(container.isRunning()).thenReturn(true);

		assertThat(subscription.isRunning()).isTrue();
	}
}
