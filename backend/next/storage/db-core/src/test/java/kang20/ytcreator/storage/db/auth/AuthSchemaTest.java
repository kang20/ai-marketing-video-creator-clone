package kang20.ytcreator.storage.db.auth;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import kang20.ytcreator.model.auth.AnonymousKeyFormat;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AuthSchemaTest {

	@Test
	@Verification("auth-008")
	@DisplayName("저장 컬럼은 익명키 원문을 담는다 — 해시로 되돌리면 알림 발송 대상이 사라진다")
	void 저장_컬럼은_익명키_원문을_담는다() throws Exception {
		Column column = anonymousKeyColumn();

		int length = column.length();

		assertThat(length).isGreaterThanOrEqualTo(AnonymousKeyFormat.MAX_LENGTH);
	}

	@Test
	@DisplayName("익명키 저장 컬럼 이름은 anonymous_key 다")
	void 익명키_컬럼_이름은_anonymous_key_다() throws Exception {
		Column column = anonymousKeyColumn();

		String name = column.name();

		assertThat(name).isEqualTo("anonymous_key");
	}

	@Test
	@Verification({"auth-008", "auth-013"})
	@DisplayName("입력 상한 길이의 익명키가 잘리지 않고 저장된다")
	void 입력_상한이_저장_길이를_넘지_않는다() throws Exception {
		String atStoredLength = "a".repeat(anonymousKeyColumn().length());

		boolean valid = AnonymousKeyFormat.isValid(atStoredLength);

		assertThat(valid).isTrue();
	}

	@Test
	@Verification("auth-012")
	@DisplayName("저장 길이를 넘는 익명키는 입력 검증에서 먼저 막힌다")
	void 저장_길이를_넘는_익명키는_입력에서_막힌다() throws Exception {
		String overStoredLength = "a".repeat(anonymousKeyColumn().length() + 1);

		boolean valid = AnonymousKeyFormat.isValid(overStoredLength);

		assertThat(valid).isFalse();
	}

	private static Column anonymousKeyColumn() throws NoSuchFieldException {
		return UserEntity.class.getDeclaredField("anonymousKey").getAnnotation(Column.class);
	}
}
