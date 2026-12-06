package kang20.ytcreator.storage.db;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class FlywayMigrationTest extends MigratedMySqlTest {

	@Autowired
	Flyway flyway;

	@Test
	@DisplayName("빈 MySQL 에 마이그레이션을 끝까지 적용하면 실패한 버전 없이 엔티티 매핑 검증을 통과한다")
	void 마이그레이션_뒤_매핑_검증을_통과한다() {
		MigrationInfo[] applied = flyway.info().applied();

		assertThat(applied).isNotEmpty().noneMatch(migration -> migration.getState().isFailed());
		assertThat(flyway.info().pending()).isEmpty();
	}
}
