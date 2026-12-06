package kang20.ytcreator.support.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.stream.Stream;
import kang20.ytcreator.domain.job.model.DispatchKind;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.metric.DoneMessageDiscardedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionAcceptedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionIgnoredMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionRejectedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchFailedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchedMetricEvent;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.support.monitoring.config.MonitoringAutoConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListenerFactory;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

@Tag("context")
class MetricEventTimingTest {

	private static final String PRODUCT = "SUBTITLE";

	private static final String STAGE = "SCRIPT";

	private static final String ORDER = "order-1";

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(MonitoringAutoConfiguration.class))
		.withBean(MeterRegistry.class, SimpleMeterRegistry::new)
		.withBean(TransactionalEventListenerFactory.class)
		.withBean(PlatformTransactionManager.class, NoResourceTransactionManager::new);

	static Stream<Arguments> businessResults() {
		return Stream.of(
			Arguments.of("작업 실패", new JobFailed.ServerFault(7L, 42L, PRODUCT, FailureException.WORK_FAILED, null),
				counter("ytcreator.job.failed", "product", PRODUCT, "exception", "WORK_FAILED", "fault", "SERVER_FAULT")),
			Arguments.of("의뢰", new WorkDispatchedMetricEvent(7L, PRODUCT, STAGE, DispatchKind.FIRST),
				counter("ytcreator.worker.dispatch", "product", PRODUCT, "stage", STAGE, "kind", "first")),
			Arguments.of("완료", new WorkCompletionAcceptedMetricEvent(7L, PRODUCT, STAGE, Duration.ofMinutes(3)),
				counter("ytcreator.worker.complete", "product", PRODUCT, "stage", STAGE)));
	}

	static Stream<Arguments> observations() {
		return Stream.of(
			Arguments.of("가드 거절", new WorkCompletionRejectedMetricEvent(7L, PRODUCT, STAGE),
				counter("ytcreator.worker.complete.rejected", "product", PRODUCT, "stage", STAGE)),
			Arguments.of("형식 오류 완료 버림", new DoneMessageDiscardedMetricEvent(PRODUCT),
				counter("ytcreator.worker.done.discarded", "product", PRODUCT)),
			Arguments.of("큐 넘기기 실패", new WorkDispatchFailedMetricEvent(7L, PRODUCT),
				counter("ytcreator.worker.enqueue.failed", "product", PRODUCT)),
			Arguments.of("무시한 완료", new WorkCompletionIgnoredMetricEvent(7L, PRODUCT, STAGE),
				counter("ytcreator.worker.complete.ignored", "product", PRODUCT, "stage", STAGE)));
	}

	static Stream<Arguments> allEvents() {
		return Stream.concat(businessResults(), observations());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("allEvents")
	@DisplayName("지표 사건은 트랜잭션 밖에서 발행돼도 센다")
	void 트랜잭션_밖에서_발행해도_센다(String name, Object event, Meter meter) {
		runner.run(context -> {
			context.publishEvent(event);

			assertThat(meter.count(context)).isEqualTo(1.0);
		});
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("businessResults")
	@DisplayName("업무 결과 사건은 트랜잭션이 커밋된 뒤에 센다")
	void 업무_결과는_커밋_뒤에_센다(String name, Object event, Meter meter) {
		runner.run(context -> {
			inTransaction(context, false, () -> context.publishEvent(event));

			assertThat(meter.count(context)).isEqualTo(1.0);
		});
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("businessResults")
	@DisplayName("업무 결과 사건은 트랜잭션이 롤백되면 세지 않는다")
	void 업무_결과는_롤백되면_세지_않는다(String name, Object event, Meter meter) {
		runner.run(context -> {
			inTransaction(context, true, () -> context.publishEvent(event));

			assertThat(meter.count(context)).isZero();
		});
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("observations")
	@DisplayName("거절 · 오류 관찰 사건은 트랜잭션이 롤백돼도 센다")
	void 관찰_사건은_롤백돼도_센다(String name, Object event, Meter meter) {
		runner.run(context -> {
			inTransaction(context, true, () -> context.publishEvent(event));

			assertThat(meter.count(context)).isEqualTo(1.0);
		});
	}

	private static void inTransaction(AssertableApplicationContext context, boolean rollback, Runnable work) {
		new TransactionTemplate(context.getBean(PlatformTransactionManager.class)).executeWithoutResult(status -> {
			work.run();
			if (rollback) {
				status.setRollbackOnly();
			}
		});
	}

	private static Meter counter(String name, String... tags) {
		return new Meter(name, tags);
	}

	record Meter(String name, String... tags) {

		double count(AssertableApplicationContext context) {
			Counter counter = context.getBean(MeterRegistry.class).find(name).tags(tags).counter();
			return counter == null ? 0 : counter.count();
		}

		@Override
		public String toString() {
			return name;
		}
	}

	private static final class NoResourceTransactionManager extends AbstractPlatformTransactionManager {

		@Override
		protected Object doGetTransaction() {
			return new Object();
		}

		@Override
		protected void doBegin(Object transaction, TransactionDefinition definition) {
		}

		@Override
		protected void doCommit(DefaultTransactionStatus status) {
		}

		@Override
		protected void doRollback(DefaultTransactionStatus status) {
		}
	}
}
