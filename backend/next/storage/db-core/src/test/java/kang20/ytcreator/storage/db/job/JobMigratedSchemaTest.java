package kang20.ytcreator.storage.db.job;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import kang20.ytcreator.storage.db.MigratedMySqlTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class JobMigratedSchemaTest extends MigratedMySqlTest {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	@DisplayName("마이그레이션된 jobs 의 단계 의뢰 시각 컬럼은 비어 있을 수 있는 datetime 이다 — 배포 전 행은 값이 없다")
	void 단계_의뢰_시각_컬럼은_NULL_허용_datetime_이다() throws Exception {
		Column column = JobEntity.class.getDeclaredField("stageRequestedAt").getAnnotation(Column.class);

		String found = jdbc.queryForObject(
			"select concat(data_type, ':', is_nullable) from information_schema.columns"
				+ " where table_schema = database() and table_name = 'jobs' and column_name = ?",
			String.class, column.name());

		assertThat(found).isEqualTo("datetime:YES");
	}

	@Test
	@DisplayName("마이그레이션된 jobs 의 작업 옵션 컬럼은 비어 있을 수 있는 text 다 — 옵션이 없는 작업과 배포 전 행은 값이 없다")
	void 작업_옵션_컬럼은_NULL_허용_text_다() throws Exception {
		Column column = JobEntity.class.getDeclaredField("options").getAnnotation(Column.class);

		String found = jdbc.queryForObject(
			"select concat(data_type, ':', is_nullable) from information_schema.columns"
				+ " where table_schema = database() and table_name = 'jobs' and column_name = ?",
			String.class, column.name());

		assertThat(found).isEqualTo("text:YES");
	}
}
