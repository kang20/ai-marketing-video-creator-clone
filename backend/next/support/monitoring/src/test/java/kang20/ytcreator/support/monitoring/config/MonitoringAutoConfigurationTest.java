package kang20.ytcreator.support.monitoring.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import kang20.ytcreator.support.monitoring.job.JobMetricEventListener;
import kang20.ytcreator.support.monitoring.job.JobMetricRecorder;
import kang20.ytcreator.support.monitoring.job.WorkQueueGaugeScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

@Tag("context")
class MonitoringAutoConfigurationTest {

	@Test
	@DisplayName("monitoring 의 자동 설정이 AutoConfiguration.imports 에 등재돼 있다")
	void 등재돼_있다() {
		List<String> candidates = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates();

		assertThat(candidates).contains(MonitoringAutoConfiguration.class.getName());
	}

	@Test
	@DisplayName("자동 설정만으로 job 지표 recorder · 사건 리스너 · 큐 게이지 스케줄러가 올라온다")
	void job_지표_부품이_올라온다() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(MonitoringAutoConfiguration.class))
			.withBean(MeterRegistry.class, SimpleMeterRegistry::new)
			.run(context -> assertThat(context).hasNotFailed()
				.hasSingleBean(JobMetricRecorder.class)
				.hasSingleBean(JobMetricEventListener.class)
				.hasSingleBean(WorkQueueGaugeScheduler.class));
	}
}
