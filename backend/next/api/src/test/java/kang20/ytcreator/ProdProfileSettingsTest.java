package kang20.ytcreator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

class ProdProfileSettingsTest {

	@Test
	@DisplayName("운영 프로필에서는 인증 코드 교환 연동이 켜진다")
	void 운영_프로필에서는_교환_연동이_켜진다() {
		try (ConfigurableApplicationContext context = settingsOnly("prod")) {
			String enabled = context.getEnvironment().getProperty("auth.toss.enabled");

			assertThat(enabled).isEqualTo("true");
		}
	}

	@Test
	@DisplayName("운영 프로필이 아니면 인증 코드 교환 연동은 꺼져 있다")
	void 운영_프로필이_아니면_교환_연동이_꺼진다() {
		try (ConfigurableApplicationContext context = settingsOnly()) {
			String enabled = context.getEnvironment().getProperty("auth.toss.enabled");

			assertThat(enabled).isEqualTo("false");
		}
	}

	private static ConfigurableApplicationContext settingsOnly(String... profiles) {
		return new SpringApplicationBuilder(Empty.class)
			.web(WebApplicationType.NONE)
			.profiles(profiles)
			.run();
	}

	@Configuration(proxyBeanMethods = false)
	static class Empty {
	}
}
