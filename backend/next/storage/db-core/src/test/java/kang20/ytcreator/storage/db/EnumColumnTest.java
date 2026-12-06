package kang20.ytcreator.storage.db;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@Tag("context")
@DataJpaTest
class EnumColumnTest {

	@Autowired
	private EntityManager entityManager;

	@Test
	@DisplayName("enum 값 컬럼은 DB enum 이 아니라 문자열 컬럼이다 — 값 목록은 도메인 enum 만 갖는다")
	void enum_컬럼은_문자열_컬럼이다() {
		List<Object> types = entityManager.createNativeQuery("""
				SELECT DISTINCT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS
				WHERE (TABLE_NAME, COLUMN_NAME) IN (
					('USERS', 'STATUS'), ('ADMIN_ACCOUNTS', 'GRADE'), ('ADMIN_AUDITS', 'RESULT'), ('JOBS', 'FAILURE_EXCEPTION'),
					('ENTITLEMENT_USAGES', 'PRODUCT_TYPE'), ('ENTITLEMENT_USAGES', 'STATE'),
					('PAYMENTS', 'PRODUCT_TYPE'), ('SUBSCRIPTIONS', 'SUBSCRIPTION_STATUS'),
					('SUBSCRIPTION_HISTORIES', 'SOURCE'), ('SUBSCRIPTION_HISTORIES', 'RESULT'),
					('ALARM_HISTORIES', 'NOTICE'), ('ALARM_HISTORIES', 'OUTCOME'), ('CREDIT_HISTORIES', 'GRANT_TYPE'))
				""", Object.class).getResultList();

		assertThat(types).hasSize(1).first().hasToString("CHARACTER VARYING");
	}

	@Test
	@DisplayName("enum 값 컬럼에는 값 목록 CHECK 제약이 없다 — 값을 더해도 DDL 이 필요 없다")
	void enum_컬럼에는_CHECK_제약이_없다() {
		List<Object> checks = entityManager.createNativeQuery("""
				SELECT CHECK_CLAUSE FROM INFORMATION_SCHEMA.CHECK_CONSTRAINTS
				WHERE CONSTRAINT_SCHEMA = 'PUBLIC'
				""", Object.class).getResultList();

		assertThat(checks).noneSatisfy(clause -> assertThat(clause.toString()).containsAnyOf(
			"'ACTIVE'", "'MASTER'", "'FORBIDDEN'", "'CREDIT'", "'RESERVED'", "'NO_USER_RESPONSE'", "'IN_GRACE_PERIOD'", "'WEBHOOK'",
			"'APPLIED'", "'JOB_FAILED'", "'SENT'", "'SIGNUP'"));
	}
}
