package kang20.ytcreator.domain.job.service.queue;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.stream.Stream;
import kang20.ytcreator.domain.job.model.event.metric.DoneMessageDiscardedMetricEvent;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.ApplicationEventPublisher;

class DoneQueueConsumerTest {

	private static final String ID = "1700000000000-0";

	private static final String PRODUCT = SubtitleChain.PRODUCT;

	private final WorkResultService workService = mock();

	private final ApplicationEventPublisher eventPublisher = mock();

	private final DoneQueueConsumer consumer = new DoneQueueConsumer(SubtitleChain.SPEC, workService, eventPublisher);

	@Test
	@DisplayName("대본 완료 통지는 attachScript 로 넘어가고 ACK 된다")
	void 대본_완료_통지는_SCRIPT_완료로_넘어간다() {
		when(workService.done(PRODUCT, 7L, "SCRIPT")).thenReturn(SubtitleState.COMPLETED_SCRIPT);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT"));

		verify(workService).done(PRODUCT, 7L, "SCRIPT");
	}

	@Test
	@DisplayName("자막 완료 통지는 attachSubtitle 로 넘어가고 ACK 된다")
	void 자막_완료_통지는_SUBTITLE_완료로_넘어간다() {
		when(workService.done(PRODUCT, 7L, "SUBTITLE")).thenReturn(SubtitleState.COMPLETED_SUBTITLE);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SUBTITLE"));

		verify(workService).done(PRODUCT, 7L, "SUBTITLE");
	}

	@Test
	@Verification("job-103")
	@DisplayName("완료 통지는 구독한 완료 큐의 상품으로 처리한다")
	void 완료_통지는_구독한_상품으로_처리한다() {
		when(workService.done(anyString(), anyLong(), anyString())).thenReturn(SubtitleState.COMPLETED_SCRIPT);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT"));

		verify(workService).done(SubtitleChain.PRODUCT, 7L, "SCRIPT");
	}

	@Test
	@DisplayName("거절된 통지(상태 불일치·산출물 없음)도 ACK 되고 예외가 새지 않는다")
	void 거절된_통지도_ACK_된다() {
		when(workService.done(anyString(), anyLong(), any())).thenThrow(new CoreException(ErrorType.JOB_STATE_MISMATCH));

		assertThatCode(() -> consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT"))).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("처리 실패(저장소·DB 장애)도 ACK 되고 예외가 새지 않는다 — 회복은 조정 배치 몫이다")
	void 처리_실패도_ACK_된다() {
		when(workService.done(anyString(), anyLong(), any())).thenThrow(new IllegalStateException("db unavailable"));

		assertThatCode(() -> consumer.handle(ID, Map.of("jobId", "7", "stage", "SUBTITLE"))).doesNotThrowAnyException();
	}

	@Test
	@Verification("job-109")
	@DisplayName("처리 결과가 없는 완료 통지는 성공 통지로 처리한다")
	void 처리_결과가_없으면_성공이다() {
		when(workService.done(PRODUCT, 7L, "SCRIPT")).thenReturn(SubtitleState.COMPLETED_SCRIPT);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT"));

		verify(workService).done(PRODUCT, 7L, "SCRIPT");
		verify(workService, never()).failed(anyString(), anyLong(), anyString());
	}

	@Test
	@Verification("job-109")
	@DisplayName("처리 결과가 done 인 완료 통지는 성공 통지로 처리한다")
	void 처리_결과_done_은_성공이다() {
		when(workService.done(PRODUCT, 7L, "SCRIPT")).thenReturn(SubtitleState.COMPLETED_SCRIPT);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT", "result", "done"));

		verify(workService).done(PRODUCT, 7L, "SCRIPT");
	}

	@Test
	@Verification("job-110")
	@DisplayName("처리 결과가 failed 인 통지는 그 단계의 실패로 넘기고 완료로 처리하지 않는다")
	void 실패_통지는_실패로_넘긴다() {
		when(workService.failed(PRODUCT, 7L, "SUBTITLE")).thenReturn(true);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SUBTITLE", "result", "failed", "reason", "TOO_LONG"));

		verify(workService).failed(PRODUCT, 7L, "SUBTITLE");
		verify(workService, never()).done(anyString(), anyLong(), anyString());
	}

	@Test
	@Verification("job-110")
	@DisplayName("사유 코드가 길거나 허용하지 않는 문자를 담아도 실패 통지는 그대로 처리한다")
	void 사유_코드가_어긋나도_실패로_넘긴다() {
		when(workService.failed(PRODUCT, 7L, "SCRIPT")).thenReturn(true);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT", "result", "failed", "reason", "X;".repeat(80)));

		verify(workService).failed(PRODUCT, 7L, "SCRIPT");
	}

	@Test
	@Verification("job-111")
	@DisplayName("요청 상태가 아니라 무시된 실패 통지도 ACK 되고 예외가 새지 않는다")
	void 무시된_실패_통지도_ACK_된다() {
		when(workService.failed(PRODUCT, 7L, "SCRIPT")).thenReturn(false);

		assertThatCode(() -> consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT", "result", "failed")))
			.doesNotThrowAnyException();
	}

	@Test
	@Verification("job-113")
	@DisplayName("처리 결과가 done · failed 가 아닌 통지는 포트를 부르지 않고 버린다")
	void 처리_결과가_어긋나면_버린다() {
		assertThatCode(() -> consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT", "result", "skipped")))
			.doesNotThrowAnyException();

		verifyNoInteractions(workService);
	}

	@ParameterizedTest
	@MethodSource("malformed")
	@DisplayName("형식이 어긋나 버린 완료 통지는 그 상품의 버린 완료 건수로 센다")
	void 형식이_어긋난_통지는_버린_건수로_센다(Map<String, String> fields) {
		consumer.handle(ID, fields);

		verify(eventPublisher).publishEvent(new DoneMessageDiscardedMetricEvent(PRODUCT));
	}

	@Test
	@DisplayName("처리 결과가 done · failed 가 아닌 통지도 버린 완료 건수로 센다")
	void 처리_결과가_어긋난_통지도_버린_건수로_센다() {
		consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT", "result", "skipped"));

		verify(eventPublisher).publishEvent(new DoneMessageDiscardedMetricEvent(PRODUCT));
	}

	@Test
	@DisplayName("형식이 맞는 완료 통지는 버린 완료 건수로 세지 않는다")
	void 형식이_맞는_통지는_버린_건수로_세지_않는다() {
		when(workService.done(PRODUCT, 7L, "SCRIPT")).thenReturn(SubtitleState.COMPLETED_SCRIPT);

		consumer.handle(ID, Map.of("jobId", "7", "stage", "SCRIPT"));

		verify(eventPublisher, never()).publishEvent(any(DoneMessageDiscardedMetricEvent.class));
	}

	static Stream<Map<String, String>> malformed() {
		return Stream.of(
			Map.of("stage", "SCRIPT"),
			Map.of("jobId", "7"),
			Map.of("jobId", "seven", "stage", "SCRIPT"),
			Map.of("jobId", "7", "stage", "ENCODE"));
	}

	@ParameterizedTest
	@MethodSource("malformed")
	@Verification("job-080")
	@DisplayName("형식이 어긋난 통지는 포트를 부르지 않고 버린다(ACK)")
	void 형식이_어긋난_통지는_버린다(Map<String, String> fields) {
		assertThatCode(() -> consumer.handle(ID, fields)).doesNotThrowAnyException();

		verifyNoInteractions(workService);
	}
}
