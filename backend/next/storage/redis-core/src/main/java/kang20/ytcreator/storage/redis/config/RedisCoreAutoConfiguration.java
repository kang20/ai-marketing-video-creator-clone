package kang20.ytcreator.storage.redis.config;

import io.lettuce.core.SocketOptions;
import io.lettuce.core.SocketOptions.KeepAliveOptions;
import java.time.Duration;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientOptionsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

@AutoConfiguration(after = DataRedisAutoConfiguration.class)
public class RedisCoreAutoConfiguration {
	static final Duration KEEP_ALIVE_IDLE = Duration.ofSeconds(60);
	static final Duration KEEP_ALIVE_INTERVAL = Duration.ofSeconds(10);
	static final int KEEP_ALIVE_COUNT = 3;

	@Bean
	RedisStreamClient redisStreamClient(StringRedisTemplate redisTemplate, RedisConnectionFactory connectionFactory) {
		return new RedisStreamClient(redisTemplate, connectionFactory);
	}

	@Bean
	LettuceClientOptionsBuilderCustomizer redisKeepAlive(DataRedisProperties properties) {
		return builder -> {
			SocketOptions.Builder socket = SocketOptions.builder().keepAlive(KeepAliveOptions.builder()
				.enable()
				.idle(KEEP_ALIVE_IDLE)
				.interval(KEEP_ALIVE_INTERVAL)
				.count(KEEP_ALIVE_COUNT)
				.build());
			if (properties.getConnectTimeout() != null) {
				socket.connectTimeout(properties.getConnectTimeout());
			}
			builder.socketOptions(socket.build());
		};
	}
}
