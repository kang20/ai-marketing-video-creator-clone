package kang20.ytcreator.domain.auth.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@ConditionalOnProperty(name = "auth.toss.enabled", havingValue = "true")
public class AuthTossClientConfig {

	public static final String AUTH_TOSS_REST_CLIENT = "authTossRestClient";

	static final String SSL_BUNDLE = "toss-partner";

	static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);

	static final Duration READ_TIMEOUT = Duration.ofSeconds(3);

	@Bean(AUTH_TOSS_REST_CLIENT)
	RestClient authTossRestClient(
			RestClient.Builder builder,
			SslBundles sslBundles,
			@Value("${auth.toss.base-url}") String baseUrl) {
		return builder
			.baseUrl(baseUrl)
			.requestFactory(ClientHttpRequestFactoryBuilder.jdk().build(clientSettings(sslBundles.getBundle(SSL_BUNDLE))))
			.build();
	}

	static HttpClientSettings clientSettings(SslBundle sslBundle) {
		return HttpClientSettings.ofSslBundle(sslBundle).withTimeouts(CONNECT_TIMEOUT, READ_TIMEOUT);
	}
}
