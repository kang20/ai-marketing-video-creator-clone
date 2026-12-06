package kang20.ytcreator.storage.db;

import jakarta.persistence.Entity;
import java.util.Set;
import org.hibernate.boot.model.relational.Namespace;
import org.hibernate.boot.model.relational.Sequence;
import org.hibernate.cfg.SchemaToolingSettings;
import org.hibernate.mapping.Table;
import org.hibernate.tool.schema.spi.SchemaFilter;
import org.hibernate.tool.schema.spi.SchemaFilterProvider;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

@Tag("context")
@SpringBootTest(classes = {DbCoreTestApplication.class, MigratedMySqlTest.TestEntitiesSkipped.class})
public abstract class MigratedMySqlTest {

	private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

	static {
		MYSQL.start();
	}

	@DynamicPropertySource
	static void mysql(DynamicPropertyRegistry registry) {
		registry.add("storage.datasource.core.driver-class-name", MYSQL::getDriverClassName);
		registry.add("storage.datasource.core.jdbc-url", MYSQL::getJdbcUrl);
		registry.add("storage.datasource.core.username", MYSQL::getUsername);
		registry.add("storage.datasource.core.password", MYSQL::getPassword);
		registry.add("spring.flyway.enabled", () -> true);
		registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class TestEntitiesSkipped {

		private static final Set<String> TEST_ONLY_TABLES = Set.of(
				BaseEntityTest.Probe.class.getAnnotation(Entity.class).name());

		@Bean
		HibernatePropertiesCustomizer testEntitiesSkippedOnValidate() {
			return properties -> properties.put(SchemaToolingSettings.HBM2DDL_FILTER_PROVIDER, new ProductionTablesOnly());
		}

		private static final class ProductionTablesOnly implements SchemaFilterProvider, SchemaFilter {

			@Override
			public boolean includeNamespace(Namespace namespace) {
				return true;
			}

			@Override
			public boolean includeTable(Table table) {
				return !TEST_ONLY_TABLES.contains(table.getName());
			}

			@Override
			public boolean includeSequence(Sequence sequence) {
				return true;
			}

			@Override
			public SchemaFilter getCreateFilter() {
				return SchemaFilter.ALL;
			}

			@Override
			public SchemaFilter getDropFilter() {
				return SchemaFilter.ALL;
			}

			@Override
			public SchemaFilter getTruncatorFilter() {
				return SchemaFilter.ALL;
			}

			@Override
			public SchemaFilter getMigrateFilter() {
				return SchemaFilter.ALL;
			}

			@Override
			public SchemaFilter getValidateFilter() {
				return this;
			}
		}
	}
}
