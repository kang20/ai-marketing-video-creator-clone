package kang20.ytcreator.storage.redis;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.Limit;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStreamCommands.XAddOptions;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessagesSummary;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.data.redis.stream.StreamMessageListenerContainer.StreamReadRequest;

@Slf4j
@RequiredArgsConstructor
public class RedisStreamClient {
	private final StringRedisTemplate redisTemplate;
	private final RedisConnectionFactory connectionFactory;

	public void add(String stream, Map<String, String> fields, long maxLength) {
		try {
			append(stream, fields, maxLength);
		} catch (RedisSystemException e) {
			log.warn("[redis] 스트림 추가 실패 — 한 번 다시 넣는다. stream={}, cause={}", stream, e.getMostSpecificCause().toString());
			append(stream, fields, maxLength);
		}
	}

	private void append(String stream, Map<String, String> fields, long maxLength) {
		redisTemplate.<String, String>opsForStream()
			.add(StreamRecords.newRecord().in(stream).ofMap(fields), XAddOptions.maxlen(maxLength).approximateTrimming(true));
	}

	public void ensureGroup(String stream, String group) {
		try {
			redisTemplate.opsForStream().createGroup(stream, ReadOffset.from("0-0"), group);
		} catch (DataAccessException e) {
			String cause = String.valueOf(NestedExceptionUtils.getMostSpecificCause(e).getMessage());
			if (!cause.contains("BUSYGROUP")) {
				throw e;
			}
		}
	}

	public Map<String, String> lastDeliveredIds(String stream) {
		if (!Boolean.TRUE.equals(redisTemplate.hasKey(stream))) {
			return Map.of();
		}
		Map<String, String> lastDelivered = new LinkedHashMap<>();
		redisTemplate.opsForStream().groups(stream)
			.forEach(group -> lastDelivered.put(group.groupName(), group.lastDeliveredId()));
		return lastDelivered;
	}

	public Optional<String> firstId(String stream) {
		return firstIdOf(redisTemplate.<String, String>opsForStream().range(stream, Range.unbounded(), Limit.limit().count(1)));
	}

	public Optional<String> firstIdAfter(String stream, String id) {
		return redisTemplate.<String, String>opsForStream()
			.range(stream, Range.rightUnbounded(Range.Bound.inclusive(id)), Limit.limit().count(2)).stream()
			.map(record -> record.getId().getValue())
			.filter(found -> !found.equals(id))
			.findFirst();
	}

	public Optional<String> oldestPendingId(String stream, String group) {
		PendingMessagesSummary summary = redisTemplate.opsForStream().pending(stream, group);
		if (summary == null || summary.getTotalPendingMessages() == 0) {
			return Optional.empty();
		}
		return Optional.ofNullable(summary.minMessageId());
	}

	private static Optional<String> firstIdOf(List<MapRecord<String, String, String>> records) {
		return records == null || records.isEmpty() ? Optional.empty() : Optional.of(records.getFirst().getId().getValue());
	}

	public RedisStreamSubscription subscribe(String stream, String group, String consumer, RedisStreamHandler handler) {
		ensureGroup(stream, group);

		var container = StreamMessageListenerContainer.create(connectionFactory);
		container.register(
			StreamReadRequest.builder(StreamOffset.create(stream, ReadOffset.lastConsumed()))
				.consumer(Consumer.from(group, consumer))
				.autoAcknowledge(false)
				.cancelOnError(t -> false)
				.errorHandler(RedisStreamSubscription::readFailed)
				.build(),
			acknowledging(stream, group, handler));
		return new RedisStreamSubscription(container);
	}

	StreamListener<String, MapRecord<String, String, String>> acknowledging(String stream, String group,
			RedisStreamHandler handler) {
		return message -> {
			try {
				handler.handle(message.getId().getValue(), message.getValue());
			} finally {
				redisTemplate.opsForStream().acknowledge(stream, group, message.getId());
			}
		};
	}
}
