package kang20.ytcreator.domain.job.service.queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.job.PlainChain;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class WorkQueueAgeReaderTest {

	private static final String PRODUCT = SubtitleChain.PRODUCT;

	private static final String WORK = "test:subtitle:work";

	private static final String DONE = "test:subtitle:done";

	private static final long FIVE_MINUTES = TimeUnit.MINUTES.toMillis(5);

	private static final long TWO_MINUTES = TimeUnit.MINUTES.toMillis(2);

	private final RedisStreamClient streamClient = mock();

	private final JobChains jobChains = mock();

	private final WorkStreams streams = new WorkStreams("test:{product}:work", "test:{product}:done", 1000);

	private WorkQueueAgeReader reader;

	@BeforeEach
	void reader() {
		when(jobChains.all()).thenReturn(List.of(new SubtitleChain(mock(ArtifactStorage.class)), new PlainChain()));
		when(streamClient.lastDeliveredIds(WORK)).thenReturn(Map.of());
		when(streamClient.lastDeliveredIds(DONE)).thenReturn(Map.of());
		when(streamClient.firstId(WORK)).thenReturn(Optional.empty());
		reader = new WorkQueueAgeReader(jobChains, streamClient, streams);
	}

	@Test
	@DisplayName("큐 상품은 워커 단계가 있는 상품뿐이다")
	void 큐_상품은_워커_단계가_있는_상품이다() {
		assertThat(reader.products()).containsExactly(PRODUCT);
	}

	@Test
	@DisplayName("그룹이 없으면 가져가지 않은 가장 오래된 의뢰는 작업 큐의 첫 메시지다")
	void 그룹이_없으면_첫_메시지_기준이다() {
		when(streamClient.firstId(WORK)).thenReturn(Optional.of(idAgo(FIVE_MINUTES)));

		Duration waiting = reader.oldestWaiting(PRODUCT);

		assertThat(seconds(waiting)).isCloseTo(300, within(5.0));
	}

	@Test
	@DisplayName("가져가지 않은 가장 오래된 의뢰는 그룹이 마지막으로 내준 ID 다음 메시지의 시각으로 잰다")
	void 마지막으로_내준_ID_다음_메시지로_잰다() {
		String lastDelivered = idAgo(FIVE_MINUTES + 1000);
		when(streamClient.lastDeliveredIds(WORK)).thenReturn(Map.of("worker", lastDelivered));
		when(streamClient.firstIdAfter(WORK, lastDelivered)).thenReturn(Optional.of(idAgo(TWO_MINUTES)));

		Duration waiting = reader.oldestWaiting(PRODUCT);

		assertThat(seconds(waiting)).isCloseTo(120, within(5.0));
	}

	@Test
	@DisplayName("그룹이 여럿이면 가장 오래 기다린 의뢰의 경과 시간을 낸다")
	void 그룹이_여럿이면_가장_큰_값이다() {
		Map<String, String> groups = new LinkedHashMap<>();
		groups.put("worker-a", "1-0");
		groups.put("worker-b", "2-0");
		when(streamClient.lastDeliveredIds(WORK)).thenReturn(groups);
		when(streamClient.firstIdAfter(WORK, "1-0")).thenReturn(Optional.of(idAgo(TWO_MINUTES)));
		when(streamClient.firstIdAfter(WORK, "2-0")).thenReturn(Optional.of(idAgo(FIVE_MINUTES)));

		Duration waiting = reader.oldestWaiting(PRODUCT);

		assertThat(seconds(waiting)).isCloseTo(300, within(5.0));
	}

	@Test
	@DisplayName("가져가지 않은 의뢰가 없으면 대기 경과 시간은 0 이다")
	void 기다리는_의뢰가_없으면_0_이다() {
		when(streamClient.lastDeliveredIds(WORK)).thenReturn(Map.of("worker", "1-0"));
		when(streamClient.firstIdAfter(WORK, "1-0")).thenReturn(Optional.empty());

		Duration waiting = reader.oldestWaiting(PRODUCT);

		assertThat(waiting).isZero();
	}

	@Test
	@DisplayName("작업 큐의 가장 오래된 미ACK 경과 시간은 그룹들의 미ACK 요약 중 가장 작은 ID 로 잰다")
	void 작업_큐_미ACK_경과_시간을_잰다() {
		when(streamClient.lastDeliveredIds(WORK)).thenReturn(Map.of("worker", "1-0"));
		when(streamClient.oldestPendingId(WORK, "worker")).thenReturn(Optional.of(idAgo(FIVE_MINUTES)));

		Duration unacked = reader.oldestUnackedWork(PRODUCT);

		assertThat(seconds(unacked)).isCloseTo(300, within(5.0));
	}

	@Test
	@DisplayName("완료 큐의 가장 오래된 미ACK 경과 시간도 따로 잰다")
	void 완료_큐_미ACK_경과_시간을_잰다() {
		when(streamClient.lastDeliveredIds(DONE)).thenReturn(Map.of("server", "1-0"));
		when(streamClient.oldestPendingId(DONE, "server")).thenReturn(Optional.of(idAgo(TWO_MINUTES)));

		Duration unacked = reader.oldestUnackedDone(PRODUCT);

		assertThat(seconds(unacked)).isCloseTo(120, within(5.0));
	}

	@Test
	@DisplayName("ACK 하지 않은 메시지가 없으면 미ACK 경과 시간은 0 이다")
	void 미ACK_가_없으면_0_이다() {
		when(streamClient.lastDeliveredIds(DONE)).thenReturn(Map.of("server", "1-0"));
		when(streamClient.oldestPendingId(DONE, "server")).thenReturn(Optional.empty());

		Duration unacked = reader.oldestUnackedDone(PRODUCT);

		assertThat(unacked).isZero();
	}

	@Test
	@DisplayName("그룹이 없는 큐의 미ACK 경과 시간은 0 이다")
	void 그룹이_없으면_미ACK_은_0_이다() {
		Duration unacked = reader.oldestUnackedWork(PRODUCT);

		assertThat(unacked).isZero();
	}

	@Test
	@DisplayName("큐 연동이 꺼져 있으면 큐 경과 시간을 내주지 않는다")
	void 큐가_꺼져_있으면_없다() {
		contextRunner()
			.withPropertyValues("job.queue.enabled=false")
			.run(context -> assertThat(context).doesNotHaveBean(WorkQueueAgeReader.class));
	}

	@Test
	@DisplayName("큐 연동이 켜져 있으면 큐 경과 시간을 내준다")
	void 큐가_켜져_있으면_있다() {
		contextRunner()
			.withPropertyValues("job.queue.enabled=true")
			.run(context -> assertThat(context).hasSingleBean(WorkQueueAgeReader.class));
	}

	private ApplicationContextRunner contextRunner() {
		return new ApplicationContextRunner()
			.withBean(JobChains.class, () -> jobChains)
			.withBean(RedisStreamClient.class, () -> streamClient)
			.withBean(WorkStreams.class, () -> streams)
			.withUserConfiguration(WorkQueueAgeReader.class);
	}

	private static double seconds(Duration age) {
		return age.toMillis() / 1000.0;
	}

	private static String idAgo(long millis) {
		return (Instant.now().toEpochMilli() - millis) + "-0";
	}
}
