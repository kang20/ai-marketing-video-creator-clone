package kang20.ytcreator.storage.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.lettuce.core.RedisException;
import java.net.SocketException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.Limit;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStreamCommands.XAddOptions;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessagesSummary;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamInfo.XInfoGroups;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

class RedisStreamClientTest {

	private static final String STREAM = "test:stream";

	private static final String GROUP = "test-server";

	private static final RecordId ID = RecordId.of("1700000000000-0");

	private final StreamOperations<String, String, String> ops = mock();

	private final StringRedisTemplate template = mock();

	private RedisStreamClient client;

	@BeforeEach
	void client() {
		doReturn(ops).when(template).opsForStream();
		client = new RedisStreamClient(template, mock(RedisConnectionFactory.class));
	}

	@Test
	@DisplayName("스트림에 필드를 그대로 담은 메시지 하나를 추가한다")
	void 스트림에_메시지를_추가한다() {
		client.add(STREAM, Map.of("jobId", "7", "stage", "SCRIPT"), 1000);

		MapRecord<String, String, String> record = added();
		assertThat(record.getStream()).isEqualTo(STREAM);
		assertThat(record.getValue()).containsExactlyInAnyOrderEntriesOf(Map.of("jobId", "7", "stage", "SCRIPT"));
	}

	@Test
	@Verification("job-114")
	@DisplayName("메시지를 넣을 때 스트림 길이를 상한 근처로 근사 트리밍한다")
	void 넣을_때_근사_트리밍한다() {
		client.add(STREAM, Map.of("jobId", "7"), 1000);

		XAddOptions options = addOptions();
		assertThat(options.getMaxlen()).isEqualTo(1000L);
		assertThat(options.isApproximateTrimming()).isTrue();
	}

	@Test
	@Verification("job-083")
	@DisplayName("스트림 추가 실패는 삼키지 않고 그대로 올린다")
	void 추가_실패는_삼키지_않는다() {
		when(ops.add(any(MapRecord.class), any(XAddOptions.class))).thenThrow(new RedisConnectionFailureException("down"));

		assertThatThrownBy(() -> client.add(STREAM, Map.of("jobId", "7"), 1000))
			.isInstanceOf(RedisConnectionFailureException.class);
	}

	@Test
	@DisplayName("분류되지 않은 Redis 예외로 추가에 실패하면 즉시 한 번 다시 넣는다")
	void 분류되지_않은_예외면_다시_넣는다() {
		when(ops.add(any(MapRecord.class), any(XAddOptions.class)))
			.thenThrow(connectionReset())
			.thenReturn(ID);

		client.add(STREAM, Map.of("jobId", "7"), 1000);

		verify(ops, times(2)).add(any(MapRecord.class), any(XAddOptions.class));
	}

	@Test
	@DisplayName("다시 넣기도 실패하면 삼키지 않고 그대로 올린다")
	void 다시_넣기도_실패하면_올린다() {
		when(ops.add(any(MapRecord.class), any(XAddOptions.class)))
			.thenThrow(connectionReset())
			.thenThrow(connectionReset());

		ThrowingCallable add = () -> client.add(STREAM, Map.of("jobId", "7"), 1000);

		assertThatThrownBy(add).isInstanceOf(RedisSystemException.class);
		verify(ops, times(2)).add(any(MapRecord.class), any(XAddOptions.class));
	}

	@Test
	@DisplayName("연결 실패로 분류된 추가 실패는 다시 넣지 않는다")
	void 연결_실패는_다시_넣지_않는다() {
		when(ops.add(any(MapRecord.class), any(XAddOptions.class))).thenThrow(new RedisConnectionFailureException("down"));

		ThrowingCallable add = () -> client.add(STREAM, Map.of("jobId", "7"), 1000);

		assertThatThrownBy(add).isInstanceOf(RedisConnectionFailureException.class);
		verify(ops, times(1)).add(any(MapRecord.class), any(XAddOptions.class));
	}

	@Test
	@DisplayName("그룹이 없으면 스트림 처음부터 읽는 소비자 그룹을 만든다")
	void 그룹이_없으면_만든다() {
		when(ops.createGroup(anyString(), any(ReadOffset.class), anyString())).thenReturn("OK");

		client.ensureGroup(STREAM, GROUP);

		verify(ops).createGroup(STREAM, ReadOffset.from("0-0"), GROUP);
	}

	@Test
	@DisplayName("이미 있는 그룹(BUSYGROUP)은 오류가 아니다 — 재기동이 막히면 안 된다")
	void 이미_있는_그룹은_오류가_아니다() {
		when(ops.createGroup(anyString(), any(ReadOffset.class), anyString()))
			.thenThrow(new RedisSystemException("Error in execution",
				new IllegalStateException("BUSYGROUP Consumer Group name already exists")));

		assertThatCode(() -> client.ensureGroup(STREAM, GROUP)).doesNotThrowAnyException();
	}

	@Test
	@Verification("job-082")
	@DisplayName("Redis 에 닿지 못하면 삼키지 않는다 — 조용히 뜨면 완료 통지를 아무도 읽지 않는다")
	void 닿지_못하면_삼키지_않는다() {
		when(ops.createGroup(anyString(), any(ReadOffset.class), anyString()))
			.thenThrow(new RedisConnectionFailureException("Unable to connect to Redis"));

		assertThatThrownBy(() -> client.ensureGroup(STREAM, GROUP))
			.isInstanceOf(RedisConnectionFailureException.class);
		verify(ops).createGroup(eq(STREAM), any(ReadOffset.class), eq(GROUP));
	}

	@Test
	@Verification("job-082")
	@DisplayName("구독은 그룹부터 만든다 — Redis 에 닿지 못하면 구독을 만들지 않고 실패한다")
	void 닿지_못하면_구독하지_않는다() {
		when(ops.createGroup(anyString(), any(ReadOffset.class), anyString()))
			.thenThrow(new RedisConnectionFailureException("Unable to connect to Redis"));

		assertThatThrownBy(() -> client.subscribe(STREAM, GROUP, "server-1", (id, fields) -> { }))
			.isInstanceOf(RedisConnectionFailureException.class);
	}

	@Test
	@DisplayName("구독은 그룹을 만든 뒤 아직 읽기를 시작하지 않은 구독을 돌려준다 — 시작은 애플리케이션 기동이 한다")
	void 구독은_시작_전_구독을_돌려준다() {
		when(ops.createGroup(anyString(), any(ReadOffset.class), anyString())).thenReturn("OK");

		RedisStreamSubscription subscription = client.subscribe(STREAM, GROUP, "server-1", (id, fields) -> { });

		assertThat(subscription.isRunning()).isFalse();
		verify(ops).createGroup(STREAM, ReadOffset.from("0-0"), GROUP);
	}

	@Test
	@DisplayName("스트림 읽기 실패는 구독을 멈추지 않고 경고만 남긴다")
	void 읽기_실패는_경고만_남긴다() {
		assertThatCode(() -> RedisStreamSubscription.readFailed(new IllegalStateException("timeout")))
			.doesNotThrowAnyException();
	}

	@Test
	@DisplayName("구독한 메시지는 메시지 번호와 필드로 처리기에 넘어간다")
	void 메시지는_처리기로_넘어간다() {
		AtomicReference<String> receivedId = new AtomicReference<>();
		AtomicReference<Map<String, String>> received = new AtomicReference<>();

		client.acknowledging(STREAM, GROUP, (id, fields) -> {
			receivedId.set(id);
			received.set(fields);
		}).onMessage(message(Map.of("jobId", "7")));

		assertThat(receivedId.get()).isEqualTo(ID.getValue());
		assertThat(received.get()).containsExactlyEntriesOf(Map.of("jobId", "7"));
	}

	@Test
	@Verification("job-079")
	@DisplayName("처리기가 끝나면 메시지를 ACK 한다")
	void 처리하면_ACK_한다() {
		client.acknowledging(STREAM, GROUP, (id, fields) -> { }).onMessage(message(Map.of("jobId", "7")));

		verify(ops).acknowledge(STREAM, GROUP, ID);
	}

	@Test
	@Verification("job-079")
	@DisplayName("처리기가 실패해도 메시지를 ACK 한다")
	void 처리기가_실패해도_ACK_한다() {
		RedisStreamHandler failing = (id, fields) -> {
			throw new IllegalStateException("db unavailable");
		};

		assertThatThrownBy(() -> client.acknowledging(STREAM, GROUP, failing).onMessage(message(Map.of("jobId", "7"))))
			.isInstanceOf(IllegalStateException.class);

		verify(ops).acknowledge(STREAM, GROUP, ID);
	}

	@Test
	@DisplayName("그룹마다 마지막으로 내준 메시지 ID 를 그룹 이름과 함께 돌려준다")
	void 그룹마다_마지막으로_내준_ID_를_돌려준다() {
		when(template.hasKey(STREAM)).thenReturn(true);
		when(ops.groups(STREAM)).thenReturn(XInfoGroups.fromList(List.of(
			group("worker-a", "1700000000000-0"), group("worker-b", "1700000005000-1"))));

		Map<String, String> lastDelivered = client.lastDeliveredIds(STREAM);

		assertThat(lastDelivered).containsExactly(
			Map.entry("worker-a", "1700000000000-0"), Map.entry("worker-b", "1700000005000-1"));
	}

	@Test
	@DisplayName("스트림이 없으면 그룹 목록은 비어 있다 — XINFO 오류를 내지 않는다")
	void 스트림이_없으면_그룹이_없다() {
		when(template.hasKey(STREAM)).thenReturn(false);

		Map<String, String> lastDelivered = client.lastDeliveredIds(STREAM);

		assertThat(lastDelivered).isEmpty();
		verify(ops, never()).groups(anyString());
	}

	@Test
	@DisplayName("스트림의 첫 메시지 ID 를 돌려준다")
	void 첫_메시지_ID_를_돌려준다() {
		when(ops.range(eq(STREAM), any(Range.class), any(Limit.class))).thenReturn(List.of(record("1700000000000-0")));

		Optional<String> first = client.firstId(STREAM);

		assertThat(first).contains("1700000000000-0");
	}

	@Test
	@DisplayName("메시지가 없으면 첫 메시지 ID 가 없다")
	void 메시지가_없으면_첫_ID_가_없다() {
		when(ops.range(eq(STREAM), any(Range.class), any(Limit.class))).thenReturn(List.of());

		Optional<String> first = client.firstId(STREAM);

		assertThat(first).isEmpty();
	}

	@Test
	@DisplayName("주어진 ID 바로 다음 메시지 ID 를 돌려준다 — 주어진 ID 자신은 건너뛴다")
	void 주어진_ID_다음_메시지를_돌려준다() {
		when(ops.range(eq(STREAM), any(Range.class), any(Limit.class)))
			.thenReturn(List.of(record("1700000000000-0"), record("1700000001000-0")));

		Optional<String> next = client.firstIdAfter(STREAM, "1700000000000-0");

		assertThat(next).contains("1700000001000-0");
	}

	@Test
	@DisplayName("주어진 ID 가 지워졌으면 그 뒤 첫 메시지를 돌려준다")
	void 주어진_ID_가_없으면_그_뒤_첫_메시지다() {
		when(ops.range(eq(STREAM), any(Range.class), any(Limit.class))).thenReturn(List.of(record("1700000002000-0")));

		Optional<String> next = client.firstIdAfter(STREAM, "1700000000000-0");

		assertThat(next).contains("1700000002000-0");
	}

	@Test
	@DisplayName("주어진 ID 뒤에 메시지가 없으면 다음 메시지 ID 가 없다")
	void 뒤에_메시지가_없으면_없다() {
		when(ops.range(eq(STREAM), any(Range.class), any(Limit.class))).thenReturn(List.of(record("1700000000000-0")));

		Optional<String> next = client.firstIdAfter(STREAM, "1700000000000-0");

		assertThat(next).isEmpty();
	}

	@Test
	@DisplayName("ACK 하지 않은 메시지 중 가장 작은 ID 를 돌려준다")
	void 가장_오래된_미ACK_ID_를_돌려준다() {
		when(ops.pending(STREAM, GROUP)).thenReturn(new PendingMessagesSummary(GROUP, 2,
			Range.closed("1700000000000-0", "1700000009000-0"), Map.of("server-1", 2L)));

		Optional<String> oldest = client.oldestPendingId(STREAM, GROUP);

		assertThat(oldest).contains("1700000000000-0");
	}

	@Test
	@DisplayName("ACK 하지 않은 메시지가 없으면 가장 오래된 미ACK ID 가 없다")
	void 미ACK_가_없으면_없다() {
		when(ops.pending(STREAM, GROUP)).thenReturn(new PendingMessagesSummary(GROUP, 0, Range.unbounded(), Map.of()));

		Optional<String> oldest = client.oldestPendingId(STREAM, GROUP);

		assertThat(oldest).isEmpty();
	}

	@Test
	@DisplayName("스트림 존재 여부를 답하지 못하면 그룹 목록은 비어 있다")
	void 존재_여부를_모르면_그룹이_없다() {
		when(template.hasKey(STREAM)).thenReturn(null);

		Map<String, String> lastDelivered = client.lastDeliveredIds(STREAM);

		assertThat(lastDelivered).isEmpty();
	}

	@Test
	@DisplayName("범위 조회가 답을 주지 않으면 첫 메시지 ID 가 없다")
	void 범위_조회가_비면_첫_ID_가_없다() {
		when(ops.range(eq(STREAM), any(Range.class), any(Limit.class))).thenReturn(null);

		Optional<String> first = client.firstId(STREAM);

		assertThat(first).isEmpty();
	}

	@Test
	@DisplayName("미ACK 요약이 답을 주지 않으면 가장 오래된 미ACK ID 가 없다")
	void 미ACK_요약이_없으면_없다() {
		when(ops.pending(STREAM, GROUP)).thenReturn(null);

		Optional<String> oldest = client.oldestPendingId(STREAM, GROUP);

		assertThat(oldest).isEmpty();
	}

	@SuppressWarnings("unchecked")
	private MapRecord<String, String, String> added() {
		ArgumentCaptor<MapRecord<String, String, String>> captor = ArgumentCaptor.forClass(MapRecord.class);
		verify(ops).add(captor.capture(), any(XAddOptions.class));
		return captor.getValue();
	}

	private XAddOptions addOptions() {
		ArgumentCaptor<XAddOptions> captor = ArgumentCaptor.forClass(XAddOptions.class);
		verify(ops).add(any(MapRecord.class), captor.capture());
		return captor.getValue();
	}

	private static RedisSystemException connectionReset() {
		return new RedisSystemException("Redis exception", new RedisException(new SocketException("Connection reset")));
	}

	private static List<Object> group(String name, String lastDeliveredId) {
		return List.of("name", name, "consumers", 1L, "pending", 0L, "last-delivered-id", lastDeliveredId);
	}

	private static MapRecord<String, String, String> record(String id) {
		return StreamRecords.newRecord().in(STREAM).ofMap(Map.of("jobId", "7")).withId(RecordId.of(id));
	}

	private static MapRecord<String, String, String> message(Map<String, String> fields) {
		return StreamRecords.newRecord().in(STREAM).ofMap(fields).withId(ID);
	}
}
