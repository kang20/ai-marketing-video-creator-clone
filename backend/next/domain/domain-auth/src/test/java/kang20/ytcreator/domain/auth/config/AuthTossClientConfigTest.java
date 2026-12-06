package kang20.ytcreator.domain.auth.config;

import static kang20.ytcreator.domain.auth.config.AuthTossClientConfig.AUTH_TOSS_REST_CLIENT;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import kang20.ytcreator.domain.auth.model.ExchangeResult;
import kang20.ytcreator.domain.auth.service.TossAnonymousKeyClient;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslStoreBundle;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AuthTossClientConfigTest {

	private static final String PASSWORD = "test-keystore-pw";

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(SslAutoConfiguration.class, RestClientAutoConfiguration.class))
		.withUserConfiguration(AuthTossClientConfig.class)
		.withPropertyValues("auth.toss.base-url=https://toss.test");

	@Test
	@Verification("auth-068")
	@DisplayName("교환 연동을 켜지 않으면 교환 클라이언트를 만들지 않는다")
	void 꺼져_있으면_클라이언트를_만들지_않는다() {
		contextRunner.run(context -> assertThat(context).doesNotHaveBean(AUTH_TOSS_REST_CLIENT));
	}

	@Test
	@DisplayName("교환 연동이 꺼져 있어도 교환기는 뜨고, 교환은 토스 사정 실패로 끝난다")
	void 꺼져_있으면_교환은_토스_사정_실패다() {
		contextRunner.withUserConfiguration(TossAnonymousKeyClient.class)
			.run(context -> assertThat(context.getBean(TossAnonymousKeyClient.class).exchange("code"))
				.isEqualTo(ExchangeResult.unavailable()));
	}

	@Test
	@DisplayName("켜져 있으면 결제 · 알림과 같은 toss-partner 인증서로 mTLS 클라이언트가 조립된다")
	void 켜져_있으면_toss_partner_인증서로_조립된다(@TempDir Path tempDir) throws Exception {
		String keystore = emptyKeystore(tempDir).toUri().toString();

		contextRunner.withPropertyValues(enabledWithBundle(keystore))
			.run(context -> assertThat(context).hasBean(AUTH_TOSS_REST_CLIENT));
	}

	@Test
	@DisplayName("켜져 있는데 toss-partner 인증서 설정이 없으면 기동을 중단한다")
	void 인증서_설정이_없으면_기동을_중단한다() {
		contextRunner.withPropertyValues("auth.toss.enabled=true")
			.run(context -> assertThat(context).hasFailed());
	}

	@Test
	@Verification("auth-073")
	@DisplayName("교환 호출은 연결 2초 · 읽기 3초의 제한 시간을 둔다")
	void 교환_호출에는_제한_시간이_있다() {
		HttpClientSettings settings = AuthTossClientConfig.clientSettings(SslBundle.of(SslStoreBundle.NONE));

		assertThat(settings.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
		assertThat(settings.readTimeout()).isEqualTo(Duration.ofSeconds(3));
	}

	private static String[] enabledWithBundle(String location) {
		return new String[] {
			"auth.toss.enabled=true",
			"spring.ssl.bundle.jks.toss-partner.keystore.location=" + location,
			"spring.ssl.bundle.jks.toss-partner.keystore.password=" + PASSWORD,
			"spring.ssl.bundle.jks.toss-partner.keystore.type=PKCS12"
		};
	}

	private static Path emptyKeystore(Path dir) throws Exception {
		Path keystore = dir.resolve("toss.p12");
		KeyStore store = KeyStore.getInstance("PKCS12");
		store.load(null, null);
		try (OutputStream out = Files.newOutputStream(keystore)) {
			store.store(out, PASSWORD.toCharArray());
		}
		return keystore;
	}
}
