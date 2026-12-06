package kang20.ytcreator.domain.job.service.queue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = WorkQueueConfig.ENABLED, havingValue = "true")
public class WorkQueueAgeReader {
	private final RedisStreamClient streamClient;
	private final WorkStreams workStreams;
	private final List<String> products;

	public WorkQueueAgeReader(JobChains jobChains, RedisStreamClient streamClient, WorkStreams workStreams) {
		this.streamClient = streamClient;
		this.workStreams = workStreams;
		this.products = jobChains.all().stream()
			.map(JobChain::spec)
			.filter(ChainSpec::hasWorkerStages)
			.map(ChainSpec::product)
			.toList();
	}

	public List<String> products() {
		return products;
	}

	public Duration oldestWaiting(String product) {
		String stream = workStreams.workOf(product);
		long now = Instant.now().toEpochMilli();
		Map<String, String> groups = streamClient.lastDeliveredIds(stream);
		if (groups.isEmpty()) {
			return Duration.ofMillis(ageOf(streamClient.firstId(stream), now));
		}
		return Duration.ofMillis(groups.values().stream()
			.mapToLong(lastDelivered -> ageOf(streamClient.firstIdAfter(stream, lastDelivered), now))
			.max()
			.orElse(0));
	}

	public Duration oldestUnackedWork(String product) {
		return oldestUnacked(workStreams.workOf(product));
	}

	public Duration oldestUnackedDone(String product) {
		return oldestUnacked(workStreams.doneOf(product));
	}

	private Duration oldestUnacked(String stream) {
		long now = Instant.now().toEpochMilli();
		return Duration.ofMillis(streamClient.lastDeliveredIds(stream).keySet().stream()
			.mapToLong(group -> ageOf(streamClient.oldestPendingId(stream, group), now))
			.max()
			.orElse(0));
	}

	private static long ageOf(Optional<String> messageId, long now) {
		return messageId.map(id -> Math.max(0, now - Long.parseLong(id.substring(0, id.indexOf('-'))))).orElse(0L);
	}
}
