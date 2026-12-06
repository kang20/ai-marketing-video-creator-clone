package kang20.ytcreator.domain.job.service.queue;

import java.util.List;
import kang20.ytcreator.storage.redis.RedisStreamSubscription;
import org.springframework.context.SmartLifecycle;

public class DoneQueueSubscriptions implements SmartLifecycle {
	private final List<RedisStreamSubscription> subscriptions;

	public DoneQueueSubscriptions(List<RedisStreamSubscription> subscriptions) {
		this.subscriptions = List.copyOf(subscriptions);
	}

	public List<RedisStreamSubscription> subscriptions() {
		return subscriptions;
	}

	@Override
	public void start() {
		subscriptions.forEach(RedisStreamSubscription::start);
	}

	@Override
	public void stop() {
		subscriptions.forEach(RedisStreamSubscription::stop);
	}

	@Override
	public boolean isRunning() {
		return !subscriptions.isEmpty() && subscriptions.stream().allMatch(RedisStreamSubscription::isRunning);
	}
}
