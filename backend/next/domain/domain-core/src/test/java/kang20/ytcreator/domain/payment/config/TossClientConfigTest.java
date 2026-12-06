package kang20.ytcreator.domain.payment.config;

import static kang20.ytcreator.domain.payment.config.TossClientConfig.TOSS_REST_CLIENT;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class TossClientConfigTest {

	private static final String PASSWORD = "test-keystore-pw";

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(SslAutoConfiguration.class, RestClientAutoConfiguration.class))
		.withUserConfiguration(TossClientConfig.class)
		.withPropertyValues("payment.toss.base-url=https://toss.test");

	@Test
	@Verification("payment-023")
	@DisplayName("토스 연동을 켜지 않으면 토스 클라이언트를 만들지 않는다")
	void 꺼져_있으면_클라이언트를_만들지_않는다() {
		contextRunner.run(context -> assertThat(context).doesNotHaveBean(TOSS_REST_CLIENT));
	}

	@Test
	@Verification("payment-026")
	@DisplayName("활성인데 인증서 설정이 비면 기동을 중단한다 — 조용히 뜨지 않는다")
	void 인증서_설정이_비면_기동을_중단한다() {
		contextRunner.withPropertyValues("payment.toss.enabled=true")
			.run(context -> assertThat(context).hasFailed());
	}

	@Test
	@Verification("payment-026")
	@DisplayName("인증서 파일을 읽지 못하면 조립 실패로 기동을 중단한다")
	void 인증서를_읽지_못하면_기동을_중단한다(@TempDir Path tempDir) {
		String missing = tempDir.resolve("없는-인증서.p12").toUri().toString();

		contextRunner.withPropertyValues(enabledWithBundle(missing, PASSWORD))
			.run(context -> assertThat(context).hasFailed());
	}

	@Test
	@Verification("payment-027")
	@DisplayName("인증서를 읽지 못해 기동이 중단돼도 오류 메시지에 비밀번호가 실리지 않는다")
	void 기동_실패_메시지에_비밀번호가_없다(@TempDir Path tempDir) {
		String missing = tempDir.resolve("없는-인증서.p12").toUri().toString();

		contextRunner.withPropertyValues(enabledWithBundle(missing, "secret-password"))
			.run(context -> assertThat(stackTrace(context.getStartupFailure())).doesNotContain("secret-password"));
	}

	@Test
	@Verification("payment-025")
	@DisplayName("정상 인증서면 mTLS 클라이언트가 조립된다")
	void 정상_인증서면_조립된다(@TempDir Path tempDir) throws Exception {
		String keystore = emptyKeystore(tempDir).toUri().toString();

		contextRunner.withPropertyValues(enabledWithBundle(keystore, PASSWORD))
			.run(context -> assertThat(context).hasBean(TOSS_REST_CLIENT));
	}

	private static String[] enabledWithBundle(String location, String password) {
		return new String[] {
			"payment.toss.enabled=true",
			"spring.ssl.bundle.jks.toss-partner.keystore.location=" + location,
			"spring.ssl.bundle.jks.toss-partner.keystore.password=" + password,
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

	private static String stackTrace(Throwable failure) {
		StringWriter out = new StringWriter();
		failure.printStackTrace(new PrintWriter(out));
		return out.toString();
	}
}
