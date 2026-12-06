package kang20.ytcreator;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;

class StorageWiringTest extends ContextTest {

	@Autowired
	private ApplicationContext context;

	@Autowired
	private Environment environment;

	@Test
	@DisplayName("db-core 가 붙어 데이터소스와 EntityManagerFactory 가 올라온다")
	void 저장소가_붙는다() {
		boolean hasEntityManagerFactory = context.containsBean("entityManagerFactory");

		assertThat(hasEntityManagerFactory).isTrue();
	}

	@Test
	@DisplayName("db-core 가 붙어 컨텍스트에서 데이터소스를 꺼낼 수 있다")
	void 데이터소스를_꺼낼_수_있다() {
		DataSource dataSource = context.getBean(DataSource.class);

		assertThat(dataSource).isNotNull();
	}

	@Test
	@DisplayName("커넥션 풀은 db-core 가 직접 선언한다 — 자동 설정이 만든 이름 없는 것이 아니다")
	void 커넥션_풀은_db_core_것이다() {
		String[] names = context.getBeanNamesForType(DataSource.class);

		assertThat(names).containsExactly("coreDataSource");
	}

	@Test
	@DisplayName("모듈 설정은 import 로 들어온다 — open-in-view 는 db-core.yml, 노출 엔드포인트는 monitoring.yml 이 정본이다")
	void 모듈_설정이_import_로_들어온다() {
		String openInView = environment.getProperty("spring.jpa.open-in-view");

		assertThat(openInView).isEqualTo("false");
	}

	@Test
	@DisplayName("monitoring.yml 의 노출 엔드포인트 설정이 import 로 들어와 prometheus 를 연다")
	void monitoring_설정이_import_로_들어온다() {
		String exposed = environment.getProperty("management.endpoints.web.exposure.include");

		assertThat(exposed).contains("prometheus");
	}

	@Test
	@Verification("auth-015")
	@DisplayName("logging.yml 의 익명키 유출 하한 설정이 import 로 들어온다")
	void logging_설정이_import_로_들어온다() {
		String jdbcErrorLevel = environment.getProperty("logging.level.org.hibernate.orm.jdbc.error");

		assertThat(jdbcErrorLevel).isEqualTo("OFF");
	}
}
