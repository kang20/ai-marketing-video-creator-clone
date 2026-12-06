package kang20.ytcreator.storage.db.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserEntityTest {

	private static final String NICKNAME = "빠른다람쥐4821";

	@Test
	@Verification("auth-008")
	@DisplayName("새 사용자는 생성자에 준 익명키를 그대로 갖는다")
	void 새_사용자는_준_익명키를_갖는다() {
		UserEntity user = new UserEntity(AnonymousKeyFixture.VALID, NICKNAME);

		String anonymousKey = user.getAnonymousKey();

		assertThat(anonymousKey).isEqualTo(AnonymousKeyFixture.VALID);
	}

	@Test
	@DisplayName("새 사용자는 저장 전 기본키가 비어 있다")
	void 새_사용자는_기본키가_비어_있다() {
		UserEntity user = new UserEntity(AnonymousKeyFixture.VALID, NICKNAME);

		Long id = user.getId();

		assertThat(id).isNull();
	}

	@Test
	@DisplayName("익명키 없이는 만들 수 없다 — null 이 저장까지 가면 UNIQUE 가 아니라 NOT NULL 로 터진다")
	void 익명키는_필수다() {
		ThrowingCallable create = () -> new UserEntity(null, NICKNAME);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@DisplayName("새 사용자는 생성자에 준 닉네임을 그대로 갖는다")
	void 새_사용자는_준_닉네임을_갖는다() {
		UserEntity user = new UserEntity(AnonymousKeyFixture.VALID, NICKNAME);

		String nickname = user.getNickname();

		assertThat(nickname).isEqualTo(NICKNAME);
	}

	@Test
	@DisplayName("닉네임 없이는 만들 수 없다")
	void 닉네임은_필수다() {
		ThrowingCallable create = () -> new UserEntity(AnonymousKeyFixture.VALID, null);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}
}
