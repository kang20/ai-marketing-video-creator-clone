package kang20.ytcreator.support.monitoring.job;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import kang20.ytcreator.domain.job.model.DispatchKind;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.metric.DoneMessageDiscardedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionAcceptedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionIgnoredMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionRejectedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchFailedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchedMetricEvent;
import kang20.ytcreator.model.job.FailureException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JobMetricEventListenerTest {

	private static final String PRODUCT = "SUBTITLE";

	private static final String STAGE = "SCRIPT";

	private final JobMetricRecorder recorder = mock();

	private final JobMetricEventListener listener = new JobMetricEventListener(recorder);

	@Test
	@DisplayName("작업 실패 사건은 상품 · 실패 예외로 실패를 센다")
	void 작업_실패를_센다() {
		listener.on(new JobFailed.ServerFault(7L, 42L, PRODUCT, FailureException.WORK_FAILED, null));

		verify(recorder).failed(PRODUCT, FailureException.WORK_FAILED);
	}

	@Test
	@DisplayName("의뢰 사건은 상품 · 단계 · 의뢰 종류로 의뢰를 센다")
	void 의뢰를_센다() {
		listener.on(new WorkDispatchedMetricEvent(7L, PRODUCT, STAGE, DispatchKind.RETRY));

		verify(recorder).dispatched(PRODUCT, STAGE, DispatchKind.RETRY);
	}

	@Test
	@DisplayName("받아들인 완료 사건은 완료와 처리 시간을 남긴다")
	void 받아들인_완료는_처리_시간을_남긴다() {
		listener.on(new WorkCompletionAcceptedMetricEvent(7L, PRODUCT, STAGE, Duration.ofMinutes(3)));

		verify(recorder).completed(PRODUCT, STAGE);
		verify(recorder).stageTook(PRODUCT, STAGE, Duration.ofMinutes(3));
	}

	@Test
	@DisplayName("처리 시간이 없는 완료 사건은 완료만 센다")
	void 처리_시간이_없으면_완료만_센다() {
		listener.on(new WorkCompletionAcceptedMetricEvent(7L, PRODUCT, STAGE, null));

		verify(recorder).completed(PRODUCT, STAGE);
		verify(recorder, never()).stageTook(anyString(), anyString(), any());
	}

	@Test
	@DisplayName("넘기기 실패 · 무시 · 거절 · 버림 사건은 각자의 지표로 센다")
	void 관찰_사건을_센다() {
		listener.on(new WorkDispatchFailedMetricEvent(7L, PRODUCT));
		listener.on(new WorkCompletionIgnoredMetricEvent(7L, PRODUCT, STAGE));
		listener.on(new WorkCompletionRejectedMetricEvent(7L, PRODUCT, STAGE));
		listener.on(new DoneMessageDiscardedMetricEvent(PRODUCT));

		verify(recorder).enqueueFailed(PRODUCT);
		verify(recorder).completeIgnored(PRODUCT, STAGE);
		verify(recorder).completeRejected(PRODUCT, STAGE);
		verify(recorder).doneDiscarded(PRODUCT);
	}

	@Test
	@DisplayName("지표를 남기다 실패해도 사건을 낸 쪽으로 예외를 올리지 않는다")
	void 리스너_실패는_격리된다() {
		doThrow(new IllegalStateException("broken")).when(recorder).enqueueFailed(anyString());

		ThrowingCallable listen = () -> listener.on(new WorkDispatchFailedMetricEvent(7L, PRODUCT));

		assertThatCode(listen).doesNotThrowAnyException();
	}
}
