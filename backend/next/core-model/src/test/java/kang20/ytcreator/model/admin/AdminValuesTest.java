package kang20.ytcreator.model.admin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminValuesTest {

	@Test
	@DisplayName("운영자 등급은 MASTER 와 OPERATOR 둘뿐이다")
	void 등급은_둘이다() {
		AdminGrade[] grades = AdminGrade.values();

		assertThat(grades).extracting(Enum::name).containsExactly("MASTER", "OPERATOR");
	}

	@Test
	@DisplayName("감사 기록의 결과는 성공 · 처리 실패 · 권한 거부 셋이다")
	void 감사_결과는_셋이다() {
		AdminAuditResult[] results = AdminAuditResult.values();

		assertThat(results).extracting(Enum::name).containsExactly("SUCCESS", "FAILED", "FORBIDDEN");
	}
}
