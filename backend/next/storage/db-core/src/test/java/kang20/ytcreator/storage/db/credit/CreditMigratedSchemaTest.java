package kang20.ytcreator.storage.db.credit;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import kang20.ytcreator.storage.db.MigratedMySqlTest;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

class CreditMigratedSchemaTest extends MigratedMySqlTest {

	private static final String FILL_GRANT_TYPE =
			"db/migration/V202611162200__credit_fill_credit_histories_grant_type.sql";

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void clean() {
		jdbc.update("delete from credit_histories");
	}

	@Test
	@Verification("credit-042")
	@DisplayName("마이그레이션된 credit_histories 의 지급한 운영자 컬럼은 비어 있을 수 있는 bigint 다 — 주문 지급 행은 운영자가 없다")
	void 지급한_운영자_컬럼은_NULL_허용_bigint_다() throws Exception {
		Column column = CreditHistoryEntity.class.getDeclaredField("adminAccountId").getAnnotation(Column.class);

		String found = columnShape(column.name());

		assertThat(found).isEqualTo("bigint:YES");
	}

	@Test
	@Verification("credit-052")
	@DisplayName("마이그레이션된 credit_histories 의 지급 종류 컬럼은 매핑과 같은 길이의 varchar 다 — 값 목록 제약이 없다")
	void 지급_종류_컬럼은_매핑과_같은_길이의_varchar_다() throws Exception {
		Column column = CreditHistoryEntity.class.getDeclaredField("grantType").getAnnotation(Column.class);

		Map<String, Object> found = jdbc.queryForMap(
				"select data_type, character_maximum_length from information_schema.columns"
						+ " where table_schema = database() and table_name = 'credit_histories' and column_name = ?",
				column.name());

		assertThat(found.get("data_type")).isEqualTo("varchar");
		assertThat(((Number) found.get("character_maximum_length")).intValue()).isEqualTo(column.length());
	}

	@Test
	@Verification("credit-051")
	@DisplayName("지급 종류 채우기는 이 규칙 전의 지급 이력을 운영자가 있으면 MANUAL, 없으면 ORDER 로 채운다")
	void 이전_지급_이력의_지급_종류를_채운다() throws Exception {
		insertLegacyRow("legacy-order", null);
		insertLegacyRow("legacy-manual", 7L);

		jdbc.update(fillScript());

		assertThat(grantTypeOf("legacy-order")).isEqualTo("ORDER");
		assertThat(grantTypeOf("legacy-manual")).isEqualTo("MANUAL");
	}

	@Test
	@Verification("credit-051")
	@DisplayName("지급 종류 채우기는 이미 지급 종류가 있는 지급 이력을 바꾸지 않는다")
	void 지급_종류가_있는_이력은_바꾸지_않는다() throws Exception {
		jdbc.update("insert into credit_histories (user_id, order_id, grant_type, before_balance, after_balance,"
				+ " status, created_at, updated_at) values (42, 'signup-grant-1', 'SIGNUP', 0, 3, 'ACTIVE', now(6), now(6))");

		jdbc.update(fillScript());

		assertThat(grantTypeOf("signup-grant-1")).isEqualTo("SIGNUP");
	}

	private void insertLegacyRow(String orderId, Long adminAccountId) {
		jdbc.update("insert into credit_histories (user_id, order_id, before_balance, after_balance, admin_account_id,"
				+ " status, created_at, updated_at) values (42, ?, 0, 1, ?, 'ACTIVE', now(6), now(6))",
				orderId, adminAccountId);
	}

	private String grantTypeOf(String orderId) {
		return jdbc.queryForObject("select grant_type from credit_histories where order_id = ?", String.class, orderId);
	}

	private String columnShape(String columnName) {
		return jdbc.queryForObject(
				"select concat(data_type, ':', is_nullable) from information_schema.columns"
						+ " where table_schema = database() and table_name = 'credit_histories' and column_name = ?",
				String.class, columnName);
	}

	private static String fillScript() throws Exception {
		String script = new ClassPathResource(FILL_GRANT_TYPE).getContentAsString(StandardCharsets.UTF_8).strip();
		return script.endsWith(";") ? script.substring(0, script.length() - 1) : script;
	}
}
