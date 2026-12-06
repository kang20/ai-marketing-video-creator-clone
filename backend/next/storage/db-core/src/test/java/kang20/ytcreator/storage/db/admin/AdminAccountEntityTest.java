package kang20.ytcreator.storage.db.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.model.admin.AdminGrade;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminAccountEntityTest {

	private static final String NAME = "kang";

	private static final String KEY_HASH = "a".repeat(64);

	@Test
	@DisplayName("운영자 계정은 생성자에 준 이름 · 등급 · 키 해시를 갖는다")
	void 운영자_계정은_준_값을_갖는다() {
		AdminAccountEntity account = new AdminAccountEntity(NAME, AdminGrade.OPERATOR, KEY_HASH);

		assertThat(account).extracting(AdminAccountEntity::getName, AdminAccountEntity::getGrade,
				AdminAccountEntity::getKeyHash)
			.containsExactly(NAME, AdminGrade.OPERATOR, KEY_HASH);
	}

	@Test
	@DisplayName("등급을 바꾸면 바꾼 등급을 돌려준다")
	void 등급을_바꾼다() {
		AdminAccountEntity account = new AdminAccountEntity(NAME, AdminGrade.OPERATOR, KEY_HASH);

		account.changeGrade(AdminGrade.MASTER);

		assertThat(account.getGrade()).isEqualTo(AdminGrade.MASTER);
	}

	@Test
	@DisplayName("키 해시를 바꾸면 이전 해시는 남지 않는다")
	void 키_해시를_바꾼다() {
		AdminAccountEntity account = new AdminAccountEntity(NAME, AdminGrade.OPERATOR, KEY_HASH);

		account.replaceKeyHash("b".repeat(64));

		assertThat(account.getKeyHash()).isEqualTo("b".repeat(64));
	}

	@Test
	@DisplayName("키 해시 없이는 운영자 계정을 만들 수 없다")
	void 키_해시는_필수다() {
		ThrowingCallable create = () -> new AdminAccountEntity(NAME, AdminGrade.MASTER, null);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}
}
