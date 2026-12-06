package kang20.ytcreator.storage.db.auth;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import jakarta.persistence.Table;
import java.util.List;
import kang20.ytcreator.storage.db.MigratedMySqlTest;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class AuthMigratedSchemaTest extends MigratedMySqlTest {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	@DisplayName("마이그레이션된 익명키 컬럼 길이가 엔티티 매핑과 같다 — validate 는 길이를 보지 않는다")
	void 익명키_컬럼_길이가_매핑과_같다() throws Exception {
		Column column = UserEntity.class.getDeclaredField("anonymousKey").getAnnotation(Column.class);

		Long length = columnLength("users", column.name());

		assertThat(length).isEqualTo(column.length());
	}

	@Test
	@Verification("auth-003")
	@DisplayName("마이그레이션된 users 의 익명키 컬럼에 매핑과 같은 이름의 UNIQUE 제약이 있다")
	void 익명키_컬럼에_UNIQUE_가_있다() {
		String constraintName = UserEntity.class.getAnnotation(Table.class).uniqueConstraints()[0].name();

		List<String> columns = uniqueColumns("users", constraintName);

		assertThat(columns).containsExactly("anonymous_key");
	}

	@Test
	@DisplayName("마이그레이션된 refresh 토큰 해시 컬럼 길이가 엔티티 매핑과 같다")
	void refresh_토큰_해시_길이가_매핑과_같다() throws Exception {
		Column tokenHash = RefreshTokenEntity.class.getDeclaredField("tokenHash").getAnnotation(Column.class);

		Long length = columnLength("refresh_tokens", tokenHash.name());

		assertThat(length).isEqualTo(tokenHash.length());
	}

	@Test
	@DisplayName("refresh_tokens 의 token_hash 에 UNIQUE 제약이 있다")
	void refresh_tokens_해시에_UNIQUE_가_있다() {
		List<String> columns = uniqueColumns("refresh_tokens", "uk_refresh_tokens_token_hash");

		assertThat(columns).containsExactly("token_hash");
	}

	@Test
	@DisplayName("refresh_tokens 에 전체 폐기가 타는 user_id 인덱스가 있다")
	void refresh_tokens_에_user_id_인덱스가_있다() {
		List<String> columns = jdbc.queryForList(
				"select column_name from information_schema.statistics"
						+ " where table_schema = database() and table_name = 'refresh_tokens' and index_name = 'ix_refresh_tokens_user_id'",
				String.class);

		assertThat(columns).containsExactly("user_id");
	}

	@Test
	@DisplayName("users · refresh_tokens 에 물리 FK 가 없다")
	void 물리_FK_가_없다() {
		Integer foreignKeys = jdbc.queryForObject(
				"select count(*) from information_schema.table_constraints"
						+ " where table_schema = database() and table_name in ('users', 'refresh_tokens') and constraint_type = 'FOREIGN KEY'",
				Integer.class);

		assertThat(foreignKeys).isZero();
	}

	private Long columnLength(String table, String column) {
		return jdbc.queryForObject(
				"select character_maximum_length from information_schema.columns"
						+ " where table_schema = database() and table_name = ? and column_name = ? and data_type = 'varchar'",
				Long.class, table, column);
	}

	private List<String> uniqueColumns(String table, String constraintName) {
		return jdbc.queryForList(
				"select k.column_name from information_schema.table_constraints c"
						+ " join information_schema.key_column_usage k"
						+ " on k.constraint_schema = c.constraint_schema and k.table_name = c.table_name and k.constraint_name = c.constraint_name"
						+ " where c.table_schema = database() and c.table_name = ? and c.constraint_name = ? and c.constraint_type = 'UNIQUE'"
						+ " order by k.ordinal_position",
				String.class, table, constraintName);
	}
}
