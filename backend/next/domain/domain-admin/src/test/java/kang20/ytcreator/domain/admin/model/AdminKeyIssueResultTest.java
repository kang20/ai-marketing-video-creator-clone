package kang20.ytcreator.domain.admin.model;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminKeyIssueResultTest {

	private static final String KEY = "ytca_0123456789abcdefghijABCDEFGHIJ0123456789abc";

	@Test
	@Verification("admin-009")
	@DisplayName("발급 결과를 문자열로 남겨도 키 원문은 들어가지 않는다")
	void 문자열에_키_원문이_없다() {
		AdminKeyIssueResult result = new AdminKeyIssueResult(7L, KEY);

		String printed = result.toString();

		assertThat(printed).doesNotContain(KEY).contains("7");
	}
}
