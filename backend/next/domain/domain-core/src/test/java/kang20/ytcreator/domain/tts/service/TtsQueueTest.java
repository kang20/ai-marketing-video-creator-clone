package kang20.ytcreator.domain.tts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Map;
import java.util.Properties;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.job.service.queue.DoneQueueConsumer;
import kang20.ytcreator.domain.job.service.queue.RedisStreamWorkDispatcher;
import kang20.ytcreator.domain.job.service.queue.WorkStreams;
import kang20.ytcreator.domain.subtitle.SubtitleFixture;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.domain.tts.TtsContextTest;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.domain.tts.model.TtsWorkerStage;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;

class TtsQueueTest extends TtsContextTest {

	private static final WorkStreams STREAMS = configuredStreams();

	@Autowired
	private WorkResultService workResultService;

	@Autowired
	private ApplicationEventPublisher eventPublisher;

	@Test
	@Verification("tts-036")
	@DisplayName("목소리 작업은 목소리 상품의 작업 큐 ytcreator:voice:work 로 맡긴다")
	void 목소리_작업은_목소리_작업_큐로_맡긴다() {
		RedisStreamClient streamClient = mock();

		new RedisStreamWorkDispatcher(streamClient, STREAMS).dispatch(TtsChain.PRODUCT, new WorkOrder(7L,
			TtsWorkerStage.VOICE, List.of("jobs/7/script", "jobs/7/source"), List.of("jobs/7/subtitle", "jobs/7/video"),
			BURN));

		verify(streamClient).add(eq("ytcreator:voice:work"), anyMap(), anyLong());
	}

	@Test
	@Verification("tts-036")
	@DisplayName("자막 상품의 완료 큐와 목소리 상품의 완료 큐는 다르다")
	void 완료_큐는_상품마다_다르다() {
		assertThat(STREAMS.doneOf(TtsChain.PRODUCT)).isEqualTo("ytcreator:voice:done")
			.isNotEqualTo(STREAMS.doneOf(SubtitleChain.PRODUCT));
	}

	@Test
	@Verification("tts-037")
	@DisplayName("자막 상품의 완료 큐에 온 자막 단계 완료 통지는 목소리 작업을 옮기지 않는다")
	void 자막_완료_큐의_완료_통지는_목소리_작업을_옮기지_않는다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);

		subtitleDoneQueue().handle("1-0", Map.of("jobId", String.valueOf(jobId), "stage", "SUBTITLE"));

		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_SCRIPT.name());
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("tts-037")
	@DisplayName("자막 상품의 완료 큐에 온 목소리 단계 통지는 버리고 목소리 작업을 옮기지 않는다")
	void 자막_완료_큐의_목소리_단계_통지는_버린다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);

		subtitleDoneQueue().handle("1-0", Map.of("jobId", String.valueOf(jobId), "stage", "VOICE"));

		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_SCRIPT.name());
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("tts-037")
	@DisplayName("자막 상품의 완료 큐에 온 실패 통지는 목소리 작업을 실패시키지 않는다")
	void 자막_완료_큐의_실패_통지는_목소리_작업을_실패시키지_않는다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();

		subtitleDoneQueue().handle("1-0",
			Map.of("jobId", String.valueOf(jobId), "stage", "SUBTITLE", "result", "failed"));

		assertThat(reload(jobId)).extracting(entity -> entity.getState(), entity -> entity.getFailureException())
			.containsExactly(TtsState.COMPLETED_SCRIPT.name(), null);
		verify(entitlementUsagePort, never()).release(anyLong());
	}

	@Test
	@Verification({"tts-036", "job-111"})
	@DisplayName("목소리 상품의 완료 큐에 온 실패 통지는 대본 생성 완료의 자막 작업을 실패시키지 않는다")
	void 목소리_완료_큐의_실패_통지는_자막_작업을_실패시키지_않는다() {
		Long jobId = subtitleJob().getId();

		voiceDoneQueue().handle("1-0", Map.of("jobId", String.valueOf(jobId), "stage", "VOICE", "result", "failed"));

		assertThat(reload(jobId)).extracting(entity -> entity.getState(), entity -> entity.getFailureException())
			.containsExactly(SubtitleState.COMPLETED_SCRIPT.name(), null);
		verify(entitlementUsagePort, never()).release(anyLong());
		verify(failedListener, never()).on(any());
	}

	@Test
	@Verification("tts-036")
	@DisplayName("목소리 상품의 완료 큐에 온 완료 통지는 대본 생성 완료의 자막 작업을 옮기지 않는다")
	void 목소리_완료_큐의_완료_통지는_자막_작업을_옮기지_않는다() {
		Long jobId = subtitleJob().getId();
		doReturn(true).when(artifactStorage).exists(anyString());

		voiceDoneQueue().handle("1-0", Map.of("jobId", String.valueOf(jobId), "stage", "VOICE"));

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SCRIPT.name());
		verify(entitlementUsagePort, never()).confirm(anyLong());
		verify(completedListener, never()).on(any());
	}

	private JobEntity subtitleJob() {
		return SubtitleFixture.job(jobRepository, owner, SubtitleState.COMPLETED_SCRIPT, JUST_NOW);
	}

	private DoneQueueConsumer voiceDoneQueue() {
		return new DoneQueueConsumer(TtsChain.SPEC, workResultService, eventPublisher);
	}

	private DoneQueueConsumer subtitleDoneQueue() {
		return new DoneQueueConsumer(SubtitleChain.SPEC, workResultService, eventPublisher);
	}

	private static WorkStreams configuredStreams() {
		YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
		yaml.setResources(new ClassPathResource("domain-core.yml"));
		Properties properties = yaml.getObject();
		return new WorkStreams(properties.getProperty("job.queue.work-stream"),
			properties.getProperty("job.queue.done-stream"),
			Long.parseLong(properties.getProperty("job.queue.work-max-length")));
	}
}
