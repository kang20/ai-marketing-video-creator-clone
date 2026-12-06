package kang20.ytcreator.model.auth;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserContextTest {

	@Test
	@Verification("auth-048")
	@DisplayName("요청자는 사용자 식별자 하나만 갖는다")
	void 요청자는_사용자_식별자만_갖는다() {
		UserContext user = new UserContext(7L);

		assertThat(UserContext.class.getRecordComponents()).extracting(component -> component.getName())
			.containsExactly("userId");
		assertThat(user.userId()).isEqualTo(7L);
	}
}
