package kang20.ytcreator.domain.job.service.queue;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Map;
import kang20.ytcreator.domain.job.model.WorkOptions;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.domain.tts.model.TtsWorkerStage;
import kang20.ytcreator.domain.tts.service.TtsChain;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RedisStreamWorkDispatcherTest {

	private static final String WORK_STREAM = "test:subtitle:work";

	private static final WorkStreams STREAMS = new WorkStreams("test:{product}:work", "test:{product}:done", 1000);

	private static final Long JOB_ID = 7L;

	private final RedisStreamClient streamClient = mock();

	private final RedisStreamWorkDispatcher dispatcher = new RedisStreamWorkDispatcher(streamClient, STREAMS);

	@Test
	@Verification({"subtitle-056", "job-078", "job-103"})
	@DisplayName("대본 의뢰는 작업 번호·단계·원본 위치·대본 위치를 작업 큐에 싣는다")
	void 대본_의뢰_메시지() {
		dispatcher.dispatch(SubtitleChain.PRODUCT, new WorkOrder(JOB_ID, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"), null));

		verify(streamClient).add(WORK_STREAM, Map.of(
			"jobId", "7", "stage", "SCRIPT", "inputKeys", "jobs/7/source", "outputKeys", "jobs/7/script"), 1000);
	}

	@Test
	@Verification("subtitle-051")
	@DisplayName("자막 의뢰는 대본과 원본을 입력으로, 자막과 완성 영상을 산출물로 싣는다")
	void 자막_의뢰_메시지() {
		dispatcher.dispatch(SubtitleChain.PRODUCT, new WorkOrder(JOB_ID, SubtitleWorkerStage.SUBTITLE,
			List.of("jobs/7/script", "jobs/7/source"), List.of("jobs/7/subtitle", "jobs/7/video"), null));

		verify(streamClient).add(WORK_STREAM, Map.of(
			"jobId", "7", "stage", "SUBTITLE",
			"inputKeys", "jobs/7/script,jobs/7/source",
			"outputKeys", "jobs/7/subtitle,jobs/7/video"), 1000);
	}

	@Test
	@Verification("job-130")
	@DisplayName("작업 옵션이 있는 의뢰는 작업 큐 메시지에 옵션을 JSON 문자열로 싣는다")
	void 작업_옵션을_JSON_문자열로_싣는다() {
		dispatcher.dispatch(TtsChain.PRODUCT, new WorkOrder(JOB_ID, TtsWorkerStage.VOICE,
			List.of("jobs/7/script", "jobs/7/source"), List.of("jobs/7/subtitle", "jobs/7/video"),
			new WorkOptions("{\"burnSubtitle\":false}")));

		verify(streamClient).add("test:voice:work", Map.of(
			"jobId", "7", "stage", "VOICE",
			"inputKeys", "jobs/7/script,jobs/7/source",
			"outputKeys", "jobs/7/subtitle,jobs/7/video",
			"options", "{\"burnSubtitle\":false}"), 1000);
	}

	@Test
	@Verification("job-132")
	@DisplayName("작업 옵션이 없는 의뢰의 작업 큐 메시지에는 옵션 필드가 없다")
	void 작업_옵션이_없으면_옵션_필드가_없다() {
		dispatcher.dispatch(SubtitleChain.PRODUCT, new WorkOrder(JOB_ID, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"), null));

		verify(streamClient).add(eq(WORK_STREAM), argThat(fields -> !fields.containsKey("options")), eq(1000L));
	}

	@Test
	@Verification("job-114")
	@DisplayName("작업 큐에 넣을 때 설정한 길이 상한을 함께 넘긴다")
	void 작업_큐_길이_상한을_넘긴다() {
		dispatcher.dispatch(SubtitleChain.PRODUCT, new WorkOrder(JOB_ID, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"), null));

		verify(streamClient).add(eq(WORK_STREAM), anyMap(), eq(1000L));
	}

	@Test
	@Verification("job-083")
	@DisplayName("큐 장애는 삼키지 않는다 — 예외가 올라가야 아웃박스가 미완료로 남는다")
	void 큐_장애는_삼키지_않는다() {
		doThrow(new IllegalStateException("down")).when(streamClient).add(anyString(), anyMap(), anyLong());

		assertThatThrownBy(() -> dispatcher.dispatch(SubtitleChain.PRODUCT,
			new WorkOrder(JOB_ID, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"), null)))
			.isInstanceOf(IllegalStateException.class);
	}
}
