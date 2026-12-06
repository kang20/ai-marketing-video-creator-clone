package kang20.ytcreator;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

class TestProfileImportTest extends ContextTest {

	@Autowired
	private Environment environment;

	@Test
	@DisplayName("테스트는 test 프로필로 돌고 main 의 모듈 설정 import 를 그대로 받는다")
	void main_설정_위에_test_프로필이_덮인다() {
		String[] activeProfiles = environment.getActiveProfiles();

		assertThat(activeProfiles).containsExactly("test");
	}

	@Test
	@DisplayName("test 프로필에서도 main 이 import 한 db-core.yml 의 open-in-view 끔이 살아 있다")
	void test_프로필에서도_db_core_설정이_살아_있다() {
		String openInView = environment.getProperty("spring.jpa.open-in-view");

		assertThat(openInView).isEqualTo("false");
	}

	@Test
	@Verification("auth-015")
	@DisplayName("test 프로필에서도 logging.yml 의 익명키 유출 방지 설정이 살아 있다")
	void test_프로필에서도_logging_설정이_살아_있다() {
		String jdbcErrorLevel = environment.getProperty("logging.level.org.hibernate.orm.jdbc.error");

		assertThat(jdbcErrorLevel).isEqualToIgnoringCase("off");
	}

	@Test
	@Verification("payment-023")
	@DisplayName("test 프로필에서도 main 이 import 한 domain-core.yml 의 토스 연동 꺼짐 기본값이 살아 있다")
	void test_프로필에서도_domain_core_설정이_살아_있다() {
		String tossEnabled = environment.getProperty("payment.toss.enabled");

		assertThat(tossEnabled).isEqualTo("false");
	}

	@Test
	@DisplayName("application-test.yml 이 저장소 접속 주소를 H2 메모리 DB 로 덮는다")
	void test_yml_이_접속_주소를_H2_로_덮는다() {
		String jdbcUrl = environment.getProperty("storage.datasource.core.jdbc-url");

		assertThat(jdbcUrl).startsWith("jdbc:h2:mem:");
	}
}
