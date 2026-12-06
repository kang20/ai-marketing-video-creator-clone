package kang20.ytcreator.domain.payment.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@ConditionalOnProperty(name = "payment.toss.enabled", havingValue = "true")
public class TossClientConfig {

	public static final String TOSS_REST_CLIENT = "tossRestClient";

	static final String SSL_BUNDLE = "toss-partner";

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);

	private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

	@Bean(TOSS_REST_CLIENT)
	RestClient tossRestClient(
			RestClient.Builder builder,
			SslBundles sslBundles,
			@Value("${payment.toss.base-url}") String baseUrl) {
		HttpClientSettings settings = HttpClientSettings.ofSslBundle(sslBundles.getBundle(SSL_BUNDLE))
			.withTimeouts(CONNECT_TIMEOUT, READ_TIMEOUT);

		return builder
			.baseUrl(baseUrl)
			.requestFactory(ClientHttpRequestFactoryBuilder.jdk().build(settings))
			.build();
	}
}
