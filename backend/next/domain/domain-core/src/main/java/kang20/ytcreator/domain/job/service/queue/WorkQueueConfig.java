package kang20.ytcreator.domain.job.service.queue;

import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = WorkQueueConfig.ENABLED, havingValue = "true")
public class WorkQueueConfig {
	static final String ENABLED = "job.queue.enabled";

	@Bean
	WorkStreams workStreams(@Value("${job.queue.work-stream}") String workStream,
			@Value("${job.queue.done-stream}") String doneStream,
			@Value("${job.queue.work-max-length}") long workMaxLength) {
		return new WorkStreams(workStream, doneStream, workMaxLength);
	}

	@Bean
	DoneQueueSubscriptions doneQueueSubscriptions(RedisStreamClient streamClient, JobChains jobChains,
			WorkResultService workResultService, ApplicationEventPublisher eventPublisher, WorkStreams workStreams,
			@Value("${job.queue.group}") String group,
			@Value("${job.queue.consumer}") String consumerName) {
		return new DoneQueueSubscriptions(jobChains.all().stream()
			.map(JobChain::spec)
			.filter(ChainSpec::hasWorkerStages)
			.map(spec -> streamClient.subscribe(workStreams.doneOf(spec.product()), group, consumerName,
				new DoneQueueConsumer(spec, workResultService, eventPublisher)))
			.toList());
	}
}
