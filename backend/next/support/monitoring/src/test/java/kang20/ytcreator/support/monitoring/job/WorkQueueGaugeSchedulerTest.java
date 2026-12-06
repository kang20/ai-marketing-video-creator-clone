package kang20.ytcreator.support.monitoring.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.job.service.queue.WorkQueueAgeReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;

class WorkQueueGaugeSchedulerTest {

	private static final String PRODUCT = "SUBTITLE";

	private final WorkQueueAgeReader reader = mock();

	private final JobMetricRecorder jobRecorder = mock();

	@Test
	@DisplayName("큐가 켜져 있으면 큐 상품마다 큐 게이지를 기동할 때 등록한다")
	void 큐_상품마다_게이지를_등록한다() {
		when(reader.products()).thenReturn(List.of(PRODUCT));

		queueScheduler(reader);

		verify(jobRecorder).registerQueues(PRODUCT);
	}

	@Test
	@DisplayName("큐가 꺼져 있으면 큐 게이지를 등록하지도 계산하지도 않는다")
	void 큐가_꺼져_있으면_아무것도_하지_않는다() {
		WorkQueueGaugeScheduler scheduler = queueScheduler(null);

		scheduler.measure();

		verifyNoInteractions(jobRecorder);
	}

	@Test
	@DisplayName("큐 게이지는 상품마다 대기 · 작업 큐 미ACK · 완료 큐 미ACK 경과 시간을 넘긴다")
	void 큐_경과_시간을_넘긴다() {
		when(reader.products()).thenReturn(List.of(PRODUCT));
		when(reader.oldestWaiting(PRODUCT)).thenReturn(Duration.ofSeconds(300));
		when(reader.oldestUnackedWork(PRODUCT)).thenReturn(Duration.ofSeconds(120));
		when(reader.oldestUnackedDone(PRODUCT)).thenReturn(Duration.ofSeconds(60));

		queueScheduler(reader).measure();

		verify(jobRecorder).oldestWaiting(PRODUCT, Duration.ofSeconds(300));
		verify(jobRecorder).oldestUnacked(PRODUCT, WorkQueue.WORK, Duration.ofSeconds(120));
		verify(jobRecorder).oldestUnacked(PRODUCT, WorkQueue.DONE, Duration.ofSeconds(60));
	}

	@Test
	@DisplayName("큐 게이지 계산 하나가 실패해도 다른 게이지는 계속 계산한다")
	void 큐_계산_하나가_실패해도_나머지는_계속한다() {
		when(reader.products()).thenReturn(List.of(PRODUCT));
		when(reader.oldestWaiting(PRODUCT)).thenThrow(new IllegalStateException("redis down"));
		when(reader.oldestUnackedWork(PRODUCT)).thenThrow(new IllegalStateException("redis down"));
		when(reader.oldestUnackedDone(PRODUCT)).thenReturn(Duration.ofSeconds(60));

		queueScheduler(reader).measure();

		verify(jobRecorder, never()).oldestWaiting(anyString(), any());
		verify(jobRecorder).oldestUnacked(PRODUCT, WorkQueue.DONE, Duration.ofSeconds(60));
	}

	@Test
	@DisplayName("큐 게이지는 1분마다 다시 계산한다")
	void 큐_게이지는_1분마다_계산한다() throws Exception {
		assertEveryMinute(WorkQueueGaugeScheduler.class.getMethod("measure"));
	}

	@SuppressWarnings("unchecked")
	private WorkQueueGaugeScheduler queueScheduler(WorkQueueAgeReader available) {
		ObjectProvider<WorkQueueAgeReader> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(available);
		return new WorkQueueGaugeScheduler(provider, jobRecorder);
	}

	private static void assertEveryMinute(Method method) {
		Scheduled scheduled = method.getAnnotation(Scheduled.class);

		assertThat(scheduled.fixedDelay()).isEqualTo(1);
		assertThat(scheduled.timeUnit()).isEqualTo(TimeUnit.MINUTES);
	}
}
