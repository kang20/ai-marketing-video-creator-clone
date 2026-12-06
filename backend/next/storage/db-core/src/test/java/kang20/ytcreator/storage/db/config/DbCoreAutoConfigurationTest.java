package kang20.ytcreator.storage.db.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.springframework.beans.factory.config.BeanDefinition;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.filter.AnnotationTypeFilter;

@Tag("context")
class DbCoreAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(
			DataSourceAutoConfiguration.class,
			HibernateJpaAutoConfiguration.class,
			DataJpaRepositoriesAutoConfiguration.class,
			CoreDataSourceAutoConfiguration.class,
			CoreJpaAutoConfiguration.class))
		.withPropertyValues(
			"storage.datasource.core.driver-class-name=org.h2.Driver",
			"storage.datasource.core.jdbc-url=jdbc:h2:mem:autoconf;MODE=MySQL;DB_CLOSE_DELAY=-1",
			"storage.datasource.core.username=sa",
			"spring.jpa.hibernate.ddl-auto=create-drop");

	@Test
	@DisplayName("진입점이 AutoConfiguration.imports 에 등재돼 있다 — 빠지면 스캔 범위 밖에서 조용히 안 붙는다")
	void 등재돼_있다() {
		ClassLoader classLoader = getClass().getClassLoader();

		List<String> candidates = ImportCandidates.load(AutoConfiguration.class, classLoader).getCandidates();

		assertThat(candidates).contains(
			CoreDataSourceAutoConfiguration.class.getName(),
			CoreJpaAutoConfiguration.class.getName());
	}

	@Test
	@DisplayName("컴포넌트 스캔 없이 자동 설정만으로 데이터소스·EntityManagerFactory 가 올라온다")
	void 스캔_없이_단독으로_붙는다() {
		runner.run(context -> assertThat(context).hasNotFailed().hasSingleBean(EntityManagerFactory.class));
	}

	@Test
	@DisplayName("자동 설정만으로 올라온 데이터소스는 coreDataSource 하나다")
	void 자동_설정의_데이터소스는_하나다() {
		runner.run(context -> assertThat(context.getBeanNamesForType(DataSource.class))
			.containsExactly("coreDataSource"));
	}

	@Test
	@DisplayName("순서를 빼면 Boot 의 기본 데이터소스가 같이 올라온다 — before 가 하는 일이 그것이다")
	void 순서가_없으면_두_벌이_된다() {
		ApplicationContextRunner withoutOrdering = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class))
			.withUserConfiguration(CoreDataSourceAutoConfiguration.class)
			.withPropertyValues(
				"storage.datasource.core.driver-class-name=org.h2.Driver",
				"storage.datasource.core.jdbc-url=jdbc:h2:mem:order;MODE=MySQL;DB_CLOSE_DELAY=-1",
				"storage.datasource.core.username=sa");

		withoutOrdering.run(context -> assertThat(context.getBeanNamesForType(DataSource.class))
			.containsExactly("coreDataSource"));
	}

	@Test
	@DisplayName("db-core 의 설정 클래스는 전부 @AutoConfiguration 이고 imports 에 등재돼 있다 — 빠지면 컴포넌트 스캔에 기대 조용히 붙는다")
	void 설정은_전부_자동_설정으로_등재된다() {
		List<String> candidates = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates();

		List<String> configurations = configurationClassesIn("kang20.ytcreator.storage.db");

		assertThat(configurations).isNotEmpty().allSatisfy(name -> assertThat(candidates).contains(name));
	}

	@Test
	@DisplayName("db-core 의 설정 클래스에는 @AutoConfiguration 이 붙어 있다 — 붙지 않으면 등재해도 스캔 제외가 걸리지 않는다")
	void 설정에는_AutoConfiguration_이_붙는다() throws Exception {
		List<String> configurations = configurationClassesIn("kang20.ytcreator.storage.db");

		for (String name : configurations) {
			assertThat(Class.forName(name).isAnnotationPresent(AutoConfiguration.class)).isTrue();
		}
	}

	private static List<String> configurationClassesIn(String basePackage) {
		ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(Configuration.class));
		return scanner.findCandidateComponents(basePackage).stream()
			.map(BeanDefinition::getBeanClassName)
			.filter(DbCoreAutoConfigurationTest::isMainClass)
			.toList();
	}

	private static boolean isMainClass(String name) {
		try {
			String location = Class.forName(name).getProtectionDomain().getCodeSource().getLocation().getPath();
			return !location.contains("/test/");
		} catch (ClassNotFoundException e) {
			throw new IllegalStateException(e);
		}
	}
}
