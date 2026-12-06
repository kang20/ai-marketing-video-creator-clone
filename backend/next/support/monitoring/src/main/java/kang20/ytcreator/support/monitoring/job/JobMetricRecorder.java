package kang20.ytcreator.support.monitoring.job;

import static kang20.ytcreator.support.monitoring.MetricIsolation.record;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import kang20.ytcreator.domain.job.model.DispatchKind;
import kang20.ytcreator.model.job.FailureException;

public class JobMetricRecorder {
	static final String JOB_FAILED = "ytcreator.job.failed";
	static final String DISPATCH = "ytcreator.worker.dispatch";
	static final String ENQUEUE_FAILED = "ytcreator.worker.enqueue.failed";
	static final String COMPLETE = "ytcreator.worker.complete";
	static final String COMPLETE_IGNORED = "ytcreator.worker.complete.ignored";
	static final String COMPLETE_REJECTED = "ytcreator.worker.complete.rejected";
	static final String DONE_DISCARDED = "ytcreator.worker.done.discarded";
	static final String STAGE = "ytcreator.worker.stage";
	static final String OLDEST_WAITING = "ytcreator.worker.queue.oldest.waiting";
	static final String OLDEST_UNACKED = "ytcreator.worker.queue.oldest.unacked";
	static final String TAG_PRODUCT = "product";
	static final String TAG_STAGE = "stage";
	static final String TAG_KIND = "kind";
	static final String TAG_EXCEPTION = "exception";
	static final String TAG_FAULT = "fault";
	static final String TAG_QUEUE = "queue";
	static final Duration STAGE_MIN = Duration.ofSeconds(1);
	static final Duration STAGE_MAX = Duration.ofHours(1);
	private static final String SECONDS = "seconds";
	private static final double MILLIS_PER_SECOND = 1000.0;

	private final MeterRegistry meterRegistry;
	private final Map<String, AtomicLong> waiting = new ConcurrentHashMap<>();
	private final Map<String, AtomicLong> unacked = new ConcurrentHashMap<>();

	public JobMetricRecorder(MeterRegistry meterRegistry) {
		this.meterRegistry = meterRegistry;
	}

	public void failed(String product, FailureException failure) {
		record(JOB_FAILED, () -> meterRegistry.counter(JOB_FAILED, TAG_PRODUCT, product,
			TAG_EXCEPTION, failure.name(), TAG_FAULT, failure.getFault().name()).increment());
	}

	public void dispatched(String product, String stage, DispatchKind kind) {
		record(DISPATCH, () -> meterRegistry.counter(DISPATCH, TAG_PRODUCT, product, TAG_STAGE, stage,
			TAG_KIND, kind.label()).increment());
	}

	public void enqueueFailed(String product) {
		record(ENQUEUE_FAILED, () -> meterRegistry.counter(ENQUEUE_FAILED, TAG_PRODUCT, product).increment());
	}

	public void completed(String product, String stage) {
		record(COMPLETE, () -> meterRegistry.counter(COMPLETE, TAG_PRODUCT, product, TAG_STAGE, stage).increment());
	}

	public void stageTook(String product, String stage, Duration elapsed) {
		record(STAGE, () -> Timer.builder(STAGE)
			.tags(TAG_PRODUCT, product, TAG_STAGE, stage)
			.publishPercentileHistogram()
			.minimumExpectedValue(STAGE_MIN)
			.maximumExpectedValue(STAGE_MAX)
			.register(meterRegistry)
			.record(elapsed));
	}

	public void completeIgnored(String product, String stage) {
		record(COMPLETE_IGNORED, () -> meterRegistry.counter(COMPLETE_IGNORED, TAG_PRODUCT, product,
			TAG_STAGE, stage).increment());
	}

	public void completeRejected(String product, String stage) {
		record(COMPLETE_REJECTED, () -> meterRegistry.counter(COMPLETE_REJECTED, TAG_PRODUCT, product,
			TAG_STAGE, stage).increment());
	}

	public void doneDiscarded(String product) {
		record(DONE_DISCARDED, () -> meterRegistry.counter(DONE_DISCARDED, TAG_PRODUCT, product).increment());
	}

	public void registerQueues(String product) {
		record(OLDEST_WAITING, () -> waiting.computeIfAbsent(product, key -> gauge(OLDEST_WAITING, product, null)));
		for (WorkQueue queue : WorkQueue.values()) {
			record(OLDEST_UNACKED, () -> unacked.computeIfAbsent(keyOf(product, queue),
				key -> gauge(OLDEST_UNACKED, product, queue)));
		}
	}

	public void oldestWaiting(String product, Duration age) {
		set(waiting.get(product), age);
	}

	public void oldestUnacked(String product, WorkQueue queue, Duration age) {
		set(unacked.get(keyOf(product, queue)), age);
	}

	private AtomicLong gauge(String name, String product, WorkQueue queue) {
		AtomicLong ageMillis = new AtomicLong();
		Gauge.Builder<AtomicLong> builder = Gauge.builder(name, ageMillis, value -> value.get() / MILLIS_PER_SECOND)
			.baseUnit(SECONDS)
			.tag(TAG_PRODUCT, product);
		if (queue != null) {
			builder.tag(TAG_QUEUE, queue.label());
		}
		builder.register(meterRegistry);
		return ageMillis;
	}

	private static void set(AtomicLong gauge, Duration age) {
		if (gauge != null) {
			gauge.set(age.toMillis());
		}
	}

	private static String keyOf(String product, WorkQueue queue) {
		return product + ":" + queue.label();
	}
}
