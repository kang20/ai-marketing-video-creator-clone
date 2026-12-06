package kang20.ytcreator.storage.redis;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;

@Slf4j
@RequiredArgsConstructor
public class RedisStreamSubscription implements SmartLifecycle {
	private final StreamMessageListenerContainer<?, ?> container;

	@Override
	public void start() {
		container.start();
	}

	@Override
	public void stop() {
		container.stop();
	}

	@Override
	public boolean isRunning() {
		return container.isRunning();
	}

	static void readFailed(Throwable cause) {
		log.warn("[redis] 스트림 읽기 실패 — 다시 시도한다. cause={}", cause.toString());
	}
}
