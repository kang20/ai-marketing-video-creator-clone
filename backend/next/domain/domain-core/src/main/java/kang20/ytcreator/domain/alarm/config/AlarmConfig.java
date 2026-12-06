package kang20.ytcreator.domain.alarm.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.task.ThreadPoolTaskExecutorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableConfigurationProperties(AlarmProperties.class)
public class AlarmConfig {

	public static final String ALARM_EXECUTOR = "alarmExecutor";

	static final String THREAD_NAME_PREFIX = "alarm-";

	@Bean(ALARM_EXECUTOR)
	ThreadPoolTaskExecutor alarmExecutor(AlarmProperties properties) {
		AlarmProperties.Pool pool = properties.executor();
		return new ThreadPoolTaskExecutorBuilder()
			.corePoolSize(pool.threads())
			.maxPoolSize(pool.threads())
			.queueCapacity(pool.queueCapacity())
			.threadNamePrefix(THREAD_NAME_PREFIX)
			.awaitTermination(true)
			.awaitTerminationPeriod(pool.awaitTermination())
			.build();
	}
}
