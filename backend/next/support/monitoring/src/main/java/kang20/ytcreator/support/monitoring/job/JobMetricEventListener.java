package kang20.ytcreator.support.monitoring.job;

import static kang20.ytcreator.support.monitoring.MetricIsolation.record;

import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.metric.DoneMessageDiscardedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionAcceptedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionIgnoredMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionRejectedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchFailedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchedMetricEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@RequiredArgsConstructor
public class JobMetricEventListener {
	private final JobMetricRecorder jobMetricRecorder;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void on(JobFailed failed) {
		record("JobFailed", () -> jobMetricRecorder.failed(failed.product(), failed.failure()));
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void on(WorkDispatchedMetricEvent dispatched) {
		record("WorkDispatched", () -> jobMetricRecorder.dispatched(dispatched.product(), dispatched.stage(),
			dispatched.kind()));
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void on(WorkCompletionAcceptedMetricEvent accepted) {
		record("WorkCompletionAccepted", () -> {
			jobMetricRecorder.completed(accepted.product(), accepted.stage());
			if (accepted.stageElapsed() != null) {
				jobMetricRecorder.stageTook(accepted.product(), accepted.stage(), accepted.stageElapsed());
			}
		});
	}

	@EventListener
	public void on(WorkDispatchFailedMetricEvent failed) {
		record("WorkDispatchFailed", () -> jobMetricRecorder.enqueueFailed(failed.product()));
	}

	@EventListener
	public void on(WorkCompletionIgnoredMetricEvent ignored) {
		record("WorkCompletionIgnored", () -> jobMetricRecorder.completeIgnored(ignored.product(), ignored.stage()));
	}

	@EventListener
	public void on(WorkCompletionRejectedMetricEvent rejected) {
		record("WorkCompletionRejected", () -> jobMetricRecorder.completeRejected(rejected.product(), rejected.stage()));
	}

	@EventListener
	public void on(DoneMessageDiscardedMetricEvent discarded) {
		record("DoneMessageDiscarded", () -> jobMetricRecorder.doneDiscarded(discarded.product()));
	}
}
