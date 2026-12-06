package kang20.ytcreator.domain.alarm.config;

import static kang20.ytcreator.domain.alarm.config.AlarmClientConfig.ALARM_REST_CLIENT;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AlarmClientConfigTest {

	private static final String PASSWORD = "test-keystore-pw";

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(SslAutoConfiguration.class, RestClientAutoConfiguration.class))
		.withUserConfiguration(AlarmConfig.class, AlarmClientConfig.class)
		.withPropertyValues("alarm.base-url=https://toss.test");

	@Test
	@Verification("alarm-015")
	@DisplayName("발송을 켜지 않으면 발송 클라이언트를 만들지 않는다")
	void 꺼져_있으면_클라이언트를_만들지_않는다() {
		contextRunner.run(context -> assertThat(context).doesNotHaveBean(ALARM_REST_CLIENT));
	}

	@Test
	@Verification("alarm-017")
	@DisplayName("발송을 켰는데 인증서 번들이 없으면 기동이 실패한다")
	void 인증서_번들이_없으면_기동이_실패한다() {
		contextRunner.withPropertyValues("alarm.enabled=true")
			.run(context -> assertThat(context).hasFailed());
	}

	@Test
	@Verification("alarm-017")
	@DisplayName("mTLS 번들로 클라이언트를 조립한다 — 번들이 없으면 여기서 기동이 실패한다")
	void 인증서_번들이_있으면_조립된다(@TempDir Path tempDir) throws Exception {
		String keystore = emptyKeystore(tempDir).toUri().toString();

		contextRunner.withPropertyValues(enabledWithBundle(keystore))
			.run(context -> assertThat(context).hasBean(ALARM_REST_CLIENT));
	}

	@Test
	@Verification("alarm-014")
	@DisplayName("발송 코드는 알림 키마다 설정에서 읽는다")
	void 발송_코드를_설정에서_읽는다() {
		contextRunner.withPropertyValues("alarm.template-codes.SCRIPT_READY=ytc-script-ready")
			.run(context -> assertThat(context.getBean(AlarmProperties.class).templateCodeOf(Notice.SCRIPT_READY))
				.contains("ytc-script-ready"));
	}

	@Test
	@Verification("alarm-014")
	@DisplayName("값을 채우지 않은 발송 코드 설정으로도 기동하고 그 발송 코드는 비어 있다")
	void 값을_채우지_않은_설정으로도_기동한다() {
		contextRunner.withPropertyValues("alarm.template-codes.JOB_FAILED=")
			.run(context -> assertThat(context.getBean(AlarmProperties.class).templateCodeOf(Notice.JOB_FAILED))
				.isEmpty());
	}

	private static String[] enabledWithBundle(String location) {
		return new String[] {
			"alarm.enabled=true",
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
