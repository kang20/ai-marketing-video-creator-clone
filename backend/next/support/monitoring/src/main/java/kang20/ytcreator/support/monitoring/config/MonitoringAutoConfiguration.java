package kang20.ytcreator.support.monitoring.config;

import io.micrometer.core.instrument.MeterRegistry;
import kang20.ytcreator.domain.job.service.queue.WorkQueueAgeReader;
import kang20.ytcreator.support.monitoring.job.JobMetricEventListener;
import kang20.ytcreator.support.monitoring.job.JobMetricRecorder;
import kang20.ytcreator.support.monitoring.job.WorkQueueGaugeScheduler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class MonitoringAutoConfiguration {

	@Bean
	JobMetricRecorder jobMetricRecorder(MeterRegistry meterRegistry) {
		return new JobMetricRecorder(meterRegistry);
	}

	@Bean
	JobMetricEventListener jobMetricEventListener(JobMetricRecorder jobMetricRecorder) {
		return new JobMetricEventListener(jobMetricRecorder);
	}

	@Bean
	WorkQueueGaugeScheduler workQueueGaugeScheduler(ObjectProvider<WorkQueueAgeReader> workQueueAgeReader,
			JobMetricRecorder jobMetricRecorder) {
		return new WorkQueueGaugeScheduler(workQueueAgeReader, jobMetricRecorder);
	}
}
