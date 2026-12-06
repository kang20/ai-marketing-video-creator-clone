package kang20.ytcreator.support.monitoring.job;

import static kang20.ytcreator.support.monitoring.MetricIsolation.record;

import java.util.List;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.job.service.queue.WorkQueueAgeReader;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;

public class WorkQueueGaugeScheduler {
	private final WorkQueueAgeReader workQueueAgeReader;
	private final JobMetricRecorder jobMetricRecorder;
	private final List<String> products;

	public WorkQueueGaugeScheduler(ObjectProvider<WorkQueueAgeReader> workQueueAgeReader,
			JobMetricRecorder jobMetricRecorder) {
		this.workQueueAgeReader = workQueueAgeReader.getIfAvailable();
		this.jobMetricRecorder = jobMetricRecorder;
		this.products = this.workQueueAgeReader == null ? List.of() : this.workQueueAgeReader.products();
		products.forEach(jobMetricRecorder::registerQueues);
	}

	@Scheduled(initialDelay = 1, fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
	public void measure() {
		products.forEach(product -> record("작업 큐 대기 " + product,
			() -> jobMetricRecorder.oldestWaiting(product, workQueueAgeReader.oldestWaiting(product))));
		products.forEach(product -> record("작업 큐 미ACK " + product,
			() -> jobMetricRecorder.oldestUnacked(product, WorkQueue.WORK, workQueueAgeReader.oldestUnackedWork(product))));
		products.forEach(product -> record("완료 큐 미ACK " + product,
			() -> jobMetricRecorder.oldestUnacked(product, WorkQueue.DONE, workQueueAgeReader.oldestUnackedDone(product))));
	}
}
