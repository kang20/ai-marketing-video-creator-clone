package kang20.ytcreator.model.auth;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserRegisteredTest {

	@Test
	@Verification("auth-010")
	@DisplayName("사용자 등록 사실은 등록된 사용자 식별자를 담는다")
	void 등록_사실은_사용자_식별자를_담는다() {
		UserRegistered registered = new UserRegistered(7L);

		Long userId = registered.userId();

		assertThat(userId).isEqualTo(7L);
	}
}
