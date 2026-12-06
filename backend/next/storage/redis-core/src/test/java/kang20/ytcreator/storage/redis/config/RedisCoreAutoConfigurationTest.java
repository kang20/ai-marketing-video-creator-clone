package kang20.ytcreator.storage.redis.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.lettuce.core.SocketOptions;
import io.lettuce.core.SocketOptions.KeepAliveOptions;
import java.time.Duration;
import java.util.List;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

@Tag("context")
class RedisCoreAutoConfigurationTest {

	@Test
	@DisplayName("redis-core 의 자동 설정이 AutoConfiguration.imports 에 등재돼 있다")
	void 등재돼_있다() {
		List<String> candidates = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates();

		assertThat(candidates).contains(RedisCoreAutoConfiguration.class.getName());
	}

	@Test
	@DisplayName("자동 설정만으로 스트림 클라이언트가 올라오고, 올라올 때 Redis 에 접속하지 않는다")
	void 스트림_클라이언트가_올라온다() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataRedisAutoConfiguration.class, RedisCoreAutoConfiguration.class))
			.withPropertyValues("spring.data.redis.port=1")
			.run(context -> assertThat(context).hasNotFailed().hasSingleBean(RedisStreamClient.class));
	}

	@Test
	@DisplayName("Redis 연결은 TCP keep-alive 를 켜고 유휴 60초 · 간격 10초 · 3회로 확인한다")
	void keep_alive_를_켠다() {
		runner().run(context -> {
			KeepAliveOptions keepAlive = socketOptions(context).getKeepAlive();

			assertThat(keepAlive.isEnabled()).isTrue();
			assertThat(keepAlive.getIdle()).isEqualTo(Duration.ofSeconds(60));
			assertThat(keepAlive.getInterval()).isEqualTo(Duration.ofSeconds(10));
			assertThat(keepAlive.getCount()).isEqualTo(3);
		});
	}

	@Test
	@DisplayName("keep-alive 를 켜도 설정한 접속 타임아웃은 그대로 남는다")
	void 접속_타임아웃을_지킨다() {
		runner().withPropertyValues("spring.data.redis.connect-timeout=3s")
			.run(context -> assertThat(socketOptions(context).getConnectTimeout()).isEqualTo(Duration.ofSeconds(3)));
	}

	private static ApplicationContextRunner runner() {
		return new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataRedisAutoConfiguration.class, RedisCoreAutoConfiguration.class))
			.withPropertyValues("spring.data.redis.port=1");
	}

	private static SocketOptions socketOptions(AssertableApplicationContext context) {
		LettuceConnectionFactory factory = context.getBean(LettuceConnectionFactory.class);
		return factory.getClientConfiguration().getClientOptions().orElseThrow().getSocketOptions();
	}
}
