package kang20.ytcreator.api.support.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;

class AdminAuditResponseAdviceTest {

	private final AdminAuditResponseAdvice advice = new AdminAuditResponseAdvice();

	@Test
	@DisplayName("운영자 기능 키가 붙은 엔드포인트의 응답만 다룬다")
	void 운영자_엔드포인트만_다룬다() throws Exception {
		boolean supported = advice.supports(returnOf("adminEndpoint"), null);

		assertThat(supported).isTrue();
	}

	@Test
	@DisplayName("운영자 엔드포인트가 아닌 응답은 다루지 않는다")
	void 다른_응답은_다루지_않는다() throws Exception {
		boolean supported = advice.supports(returnOf("userEndpoint"), null);

		assertThat(supported).isFalse();
	}

	@AdminFeature("probe")
	String adminEndpoint() {
		return "admin";
	}

	String userEndpoint() {
		return "user";
	}

	private static MethodParameter returnOf(String name) throws NoSuchMethodException {
		Method method = AdminAuditResponseAdviceTest.class.getDeclaredMethod(name);
		return new MethodParameter(method, -1);
	}
}
