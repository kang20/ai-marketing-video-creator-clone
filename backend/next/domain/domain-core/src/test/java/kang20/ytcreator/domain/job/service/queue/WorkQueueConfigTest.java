package kang20.ytcreator.domain.job.service.queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import kang20.ytcreator.domain.job.PlainChain;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.domain.tts.service.TtsChain;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import kang20.ytcreator.storage.redis.RedisStreamSubscription;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class WorkQueueConfigTest {

	private final RedisStreamClient streamClient = mock();

	private final JobChains jobChains = mock();

	private final WorkStreams streams = new WorkStreams("test:{product}:work", "test:{product}:done", 1000);

	@Test
	@Verification("job-103")
	@DisplayName("큐 연동이 켜지면 완료 큐를 설정한 그룹 · 소비자 이름으로 구독하고 완료 통지 처리기에 넘긴다")
	void 완료_큐를_구독한다() {
		RedisStreamSubscription subscription = mock();
		when(jobChains.all()).thenReturn(List.of(new SubtitleChain(mock(ArtifactStorage.class))));
		when(streamClient.subscribe(eq("test:subtitle:done"), eq("test-server"), eq("server-1"), any(DoneQueueConsumer.class)))
			.thenReturn(subscription);

		DoneQueueSubscriptions subscribed = subscriptions();

		assertThat(subscribed.subscriptions()).containsExactly(subscription);
		verify(streamClient).subscribe(eq("test:subtitle:done"), eq("test-server"), eq("server-1"), any(DoneQueueConsumer.class));
	}

	@Test
	@Verification({"job-103", "tts-036"})
	@DisplayName("목소리 상품의 완료는 목소리 상품의 완료 큐에서 읽는다")
	void 목소리_상품의_완료_큐를_구독한다() {
		RedisStreamSubscription subscription = mock();
		when(jobChains.all()).thenReturn(List.of(new TtsChain(mock(ArtifactStorage.class))));
		when(streamClient.subscribe(eq("test:voice:done"), eq("test-server"), eq("server-1"), any(DoneQueueConsumer.class)))
			.thenReturn(subscription);

		DoneQueueSubscriptions subscribed = subscriptions();

		assertThat(subscribed.subscriptions()).containsExactly(subscription);
	}

	@Test
	@DisplayName("워커 단계가 없는 상품의 완료 큐는 구독하지 않는다")
	void 워커_단계가_없는_상품은_구독하지_않는다() {
		when(jobChains.all()).thenReturn(List.of(new PlainChain()));

		DoneQueueSubscriptions subscribed = subscriptions();

		assertThat(subscribed.subscriptions()).isEmpty();
	}

	@Test
	@DisplayName("큐 이름의 {product} 는 상품 이름을 소문자로 바꿔 넣는다")
	void 큐_이름은_상품마다_다르다() {
		assertThat(streams.workOf("SUBTITLE")).isEqualTo("test:subtitle:work");
		assertThat(streams.doneOf("TTS")).isEqualTo("test:tts:done");
	}

	private DoneQueueSubscriptions subscriptions() {
		return new WorkQueueConfig().doneQueueSubscriptions(streamClient, jobChains, mock(WorkResultService.class),
			mock(ApplicationEventPublisher.class), streams, "test-server", "server-1");
	}
}
