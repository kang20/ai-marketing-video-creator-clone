package kang20.ytcreator.support.monitoring.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.DistributionStatisticConfig;
import io.micrometer.core.instrument.distribution.pause.PauseDetector;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import java.time.Duration;
import java.util.NavigableSet;
import java.util.concurrent.TimeUnit;
import java.util.function.ToDoubleFunction;
import kang20.ytcreator.domain.job.model.DispatchKind;
import kang20.ytcreator.model.job.FailureException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JobMetricRecorderTest {

	private static final String PRODUCT = "SAMPLE";

	private static final String STAGE = "WORK";

	private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

	private final JobMetricRecorder recorder = new JobMetricRecorder(registry);

	@Test
	@DisplayName("실패한 작업은 상품 · 실패 예외 · 그 예외의 귀책 라벨로 센다")
	void 실패는_상품_예외_귀책으로_센다() {
		recorder.failed(PRODUCT, FailureException.WORK_FAILED);
		recorder.failed(PRODUCT, FailureException.NO_USER_RESPONSE);

		assertThat(count(JobMetricRecorder.JOB_FAILED, "product", PRODUCT, "exception", "WORK_FAILED",
			"fault", "SERVER_FAULT")).isEqualTo(1.0);
		assertThat(count(JobMetricRecorder.JOB_FAILED, "product", PRODUCT, "exception", "NO_USER_RESPONSE",
			"fault", "ABANDONED")).isEqualTo(1.0);
	}

	@Test
	@DisplayName("의뢰는 상품 · 단계 · 종류 first · retry 로 센다")
	void 의뢰는_종류를_소문자로_센다() {
		recorder.dispatched(PRODUCT, STAGE, DispatchKind.FIRST);
		recorder.dispatched(PRODUCT, STAGE, DispatchKind.RETRY);

		assertThat(count(JobMetricRecorder.DISPATCH, "product", PRODUCT, "stage", STAGE, "kind", "first")).isEqualTo(1.0);
		assertThat(count(JobMetricRecorder.DISPATCH, "product", PRODUCT, "stage", STAGE, "kind", "retry")).isEqualTo(1.0);
	}

	@Test
	@DisplayName("큐 넘기기 실패 · 버린 완료는 상품 라벨로 센다")
	void 넘기기_실패와_버린_완료는_상품으로_센다() {
		recorder.enqueueFailed(PRODUCT);
		recorder.doneDiscarded(PRODUCT);

		assertThat(count(JobMetricRecorder.ENQUEUE_FAILED, "product", PRODUCT)).isEqualTo(1.0);
		assertThat(count(JobMetricRecorder.DONE_DISCARDED, "product", PRODUCT)).isEqualTo(1.0);
	}

	@Test
	@DisplayName("받아들인 · 무시한 · 거절한 완료는 상품 · 단계 라벨로 따로 센다")
	void 완료는_결과별로_따로_센다() {
		recorder.completed(PRODUCT, STAGE);
		recorder.completeIgnored(PRODUCT, STAGE);
		recorder.completeIgnored(PRODUCT, STAGE);
		recorder.completeRejected(PRODUCT, STAGE);

		assertThat(count(JobMetricRecorder.COMPLETE, "product", PRODUCT, "stage", STAGE)).isEqualTo(1.0);
		assertThat(count(JobMetricRecorder.COMPLETE_IGNORED, "product", PRODUCT, "stage", STAGE)).isEqualTo(2.0);
		assertThat(count(JobMetricRecorder.COMPLETE_REJECTED, "product", PRODUCT, "stage", STAGE)).isEqualTo(1.0);
	}

	@Test
	@DisplayName("단계 처리 시간은 상품 · 단계 라벨로 남긴다")
	void 처리_시간은_상품_단계로_남긴다() {
		recorder.stageTook(PRODUCT, STAGE, Duration.ofMinutes(12));

		Timer timer = registry.get(JobMetricRecorder.STAGE).tags("product", PRODUCT, "stage", STAGE).timer();
		assertThat(timer.totalTime(TimeUnit.MINUTES)).isEqualTo(12.0);
	}

	@Test
	@DisplayName("단계 처리 시간은 히스토그램 버킷을 내보낸다")
	void 처리_시간은_히스토그램이다() {
		CapturingRegistry capturing = new CapturingRegistry();

		new JobMetricRecorder(capturing).stageTook(PRODUCT, STAGE, Duration.ofMinutes(12));

		assertThat(capturing.config.isPublishingHistogram()).isTrue();
	}

	@Test
	@DisplayName("단계 처리 시간 버킷은 1초부터 1시간까지다 — 분 단위 처리가 맨 위 버킷에 몰리지 않는다")
	void 처리_시간_버킷은_1초부터_1시간까지다() {
		CapturingRegistry capturing = new CapturingRegistry();

		new JobMetricRecorder(capturing).stageTook(PRODUCT, STAGE, Duration.ofMinutes(12));

		NavigableSet<Double> buckets = capturing.config.getHistogramBuckets(true);
		assertThat(buckets.first()).isGreaterThanOrEqualTo((double) Duration.ofSeconds(1).toNanos());
		assertThat(buckets.last()).isLessThanOrEqualTo((double) Duration.ofHours(1).toNanos());
		assertThat(buckets.higher((double) Duration.ofMinutes(12).toNanos())).isNotNull();
	}

	@Test
	@DisplayName("큐 게이지는 등록하면 상품마다 대기 · 작업 큐 미ACK · 완료 큐 미ACK 를 0 으로 낸다")
	void 큐_게이지는_0_으로_등록된다() {
		recorder.registerQueues(PRODUCT);

		assertThat(gauge(JobMetricRecorder.OLDEST_WAITING, "product", PRODUCT)).isZero();
		assertThat(gauge(JobMetricRecorder.OLDEST_UNACKED, "product", PRODUCT, "queue", "work")).isZero();
		assertThat(gauge(JobMetricRecorder.OLDEST_UNACKED, "product", PRODUCT, "queue", "done")).isZero();
	}

	@Test
	@DisplayName("큐 게이지는 넘겨받은 경과 시간을 초로 낸다")
	void 큐_게이지는_경과_시간을_초로_낸다() {
		recorder.registerQueues(PRODUCT);

		recorder.oldestWaiting(PRODUCT, Duration.ofSeconds(300));
		recorder.oldestUnacked(PRODUCT, WorkQueue.WORK, Duration.ofMillis(1500));
		recorder.oldestUnacked(PRODUCT, WorkQueue.DONE, Duration.ofSeconds(120));

		assertThat(gauge(JobMetricRecorder.OLDEST_WAITING, "product", PRODUCT)).isEqualTo(300.0);
		assertThat(gauge(JobMetricRecorder.OLDEST_UNACKED, "product", PRODUCT, "queue", "work")).isEqualTo(1.5);
		assertThat(gauge(JobMetricRecorder.OLDEST_UNACKED, "product", PRODUCT, "queue", "done")).isEqualTo(120.0);
	}

	@Test
	@DisplayName("다시 등록해도 큐 게이지 값은 그대로다")
	void 다시_등록해도_값이_유지된다() {
		recorder.registerQueues(PRODUCT);
		recorder.oldestWaiting(PRODUCT, Duration.ofSeconds(300));

		recorder.registerQueues(PRODUCT);

		assertThat(gauge(JobMetricRecorder.OLDEST_WAITING, "product", PRODUCT)).isEqualTo(300.0);
	}

	@Test
	@DisplayName("등록하지 않은 상품의 큐 경과 시간은 게이지를 만들지 않는다")
	void 등록하지_않은_상품은_게이지를_만들지_않는다() {
		recorder.oldestWaiting("TTS", Duration.ofSeconds(300));
		recorder.oldestUnacked("TTS", WorkQueue.WORK, Duration.ofSeconds(300));

		assertThat(registry.find(JobMetricRecorder.OLDEST_WAITING).gauges()).isEmpty();
		assertThat(registry.find(JobMetricRecorder.OLDEST_UNACKED).gauges()).isEmpty();
	}

	@Test
	@DisplayName("프로메테우스에는 카운터는 _total, 처리 시간과 큐 게이지는 _seconds 이름으로 나간다")
	void 프로메테우스_이름() {
		PrometheusMeterRegistry prometheus = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
		JobMetricRecorder exported = new JobMetricRecorder(prometheus);
		exported.dispatched(PRODUCT, STAGE, DispatchKind.FIRST);
		exported.stageTook(PRODUCT, STAGE, Duration.ofMinutes(3));

		exported.registerQueues(PRODUCT);

		assertThat(prometheus.scrape())
			.contains("ytcreator_worker_dispatch_total{")
			.contains("ytcreator_worker_stage_seconds_bucket{")
			.contains("ytcreator_worker_queue_oldest_waiting_seconds{")
			.contains("ytcreator_worker_queue_oldest_unacked_seconds{");
	}

	@Test
	@DisplayName("지표를 남기다 실패해도 부른 쪽으로 예외를 올리지 않는다")
	void 계측_실패는_격리된다() {
		JobMetricRecorder broken = new JobMetricRecorder(mock(MeterRegistry.class));

		ThrowingCallable recordAll = () -> {
			broken.failed(PRODUCT, FailureException.WORK_FAILED);
			broken.dispatched(PRODUCT, STAGE, DispatchKind.FIRST);
			broken.enqueueFailed(PRODUCT);
			broken.completed(PRODUCT, STAGE);
			broken.stageTook(PRODUCT, STAGE, Duration.ofMinutes(1));
			broken.completeIgnored(PRODUCT, STAGE);
			broken.completeRejected(PRODUCT, STAGE);
			broken.doneDiscarded(PRODUCT);
		};

		assertThatCode(recordAll).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("큐 게이지 등록이 실패해도 예외를 올리지 않고 그 뒤 경과 시간 기록도 예외를 올리지 않는다")
	void 큐_게이지_등록_실패는_격리된다() {
		JobMetricRecorder rejecting = new JobMetricRecorder(new GaugeRejectingRegistry());

		ThrowingCallable registerAndRecord = () -> {
			rejecting.registerQueues(PRODUCT);
			rejecting.oldestWaiting(PRODUCT, Duration.ofSeconds(1));
			rejecting.oldestUnacked(PRODUCT, WorkQueue.WORK, Duration.ofSeconds(1));
			rejecting.oldestUnacked(PRODUCT, WorkQueue.DONE, Duration.ofSeconds(1));
		};

		assertThatCode(registerAndRecord).doesNotThrowAnyException();
	}

	private double count(String name, String... tags) {
		return registry.get(name).tags(tags).counter().count();
	}

	private double gauge(String name, String... tags) {
		return registry.get(name).tags(tags).gauge().value();
	}

	private static final class GaugeRejectingRegistry extends SimpleMeterRegistry {
		@Override
		protected <T> Gauge newGauge(Meter.Id id, T obj, ToDoubleFunction<T> valueFunction) {
			throw new IllegalStateException("registry closed");
		}
	}

	private static final class CapturingRegistry extends SimpleMeterRegistry {
		private DistributionStatisticConfig config;

		@Override
		protected Timer newTimer(Meter.Id id, DistributionStatisticConfig distributionStatisticConfig,
				PauseDetector pauseDetector) {
			this.config = distributionStatisticConfig;
			return super.newTimer(id, distributionStatisticConfig, pauseDetector);
		}
	}
}
