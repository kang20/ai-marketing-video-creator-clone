package kang20.ytcreator.api.support.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class UserArgumentResolverTest {

	private static final int ANNOTATED = 0;

	private static final int UNANNOTATED = 1;

	private static final int WRONG_TYPE = 2;

	private final UserArgumentResolver resolver = new UserArgumentResolver();

	@AfterEach
	void clearContext() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("@CurrentUser 가 붙은 UserId 파라미터만 지원한다")
	void CurrentUser_가_붙은_파라미터를_지원한다() throws Exception {
		MethodParameter annotated = parameter(ANNOTATED);

		boolean supported = resolver.supportsParameter(annotated);

		assertThat(supported).isTrue();
	}

	@Test
	@DisplayName("@CurrentUser 가 없는 UserContext 파라미터는 지원하지 않는다")
	void 어노테이션_없는_파라미터는_지원하지_않는다() throws Exception {
		MethodParameter unannotated = parameter(UNANNOTATED);

		boolean supported = resolver.supportsParameter(unannotated);

		assertThat(supported).isFalse();
	}

	@Test
	@DisplayName("@CurrentUser 라도 UserContext 타입이 아니면 지원하지 않는다")
	void UserContext_가_아닌_타입은_지원하지_않는다() throws Exception {
		MethodParameter wrongType = parameter(WRONG_TYPE);

		boolean supported = resolver.supportsParameter(wrongType);

		assertThat(supported).isFalse();
	}

	@Test
	@Verification("auth-048")
	@DisplayName("인증돼 있으면 게이트가 확정한 UserId 를 주입한다")
	void 인증된_요청은_요청자를_받는다() throws Exception {
		SecurityContextHolder.getContext().setAuthentication(new UserAuthentication(7L));

		UserContext user = resolver.resolveArgument(parameter(ANNOTATED), null, null, null);

		assertThat(user).isEqualTo(new UserContext(7L));
	}

	@Test
	@Verification("auth-049")
	@DisplayName("인증이 없으면 null 주입 대신 AUTH_001 로 드러낸다 — 공개 경로 오용 방어")
	void 인증이_없으면_AUTH_001_이다() throws Exception {
		MethodParameter parameter = parameter(ANNOTATED);

		ThrowingCallable resolve = () -> resolver.resolveArgument(parameter, null, null, null);

		assertAuth001(resolve);
	}

	@Test
	@Verification("auth-049")
	@DisplayName("UserAuthentication 이 아닌 인증 객체도 AUTH_001 이다")
	void 다른_인증_타입도_AUTH_001_이다() throws Exception {
		SecurityContextHolder.getContext()
			.setAuthentication(new TestingAuthenticationToken("someone", "credentials"));
		MethodParameter parameter = parameter(ANNOTATED);

		ThrowingCallable resolve = () -> resolver.resolveArgument(parameter, null, null, null);

		assertAuth001(resolve);
	}

	@SuppressWarnings("unused")
	private static void probe(@CurrentUser UserContext annotated, UserContext unannotated,
			@CurrentUser Long wrongType) {
	}

	private static MethodParameter parameter(int index) throws NoSuchMethodException {
		Method method = UserArgumentResolverTest.class
			.getDeclaredMethod("probe", UserContext.class, UserContext.class, Long.class);
		return new MethodParameter(method, index);
	}

	private static void assertAuth001(ThrowingCallable resolve) {
		assertThatThrownBy(resolve)
			.isInstanceOf(CoreException.class)
			.extracting(thrown -> ((CoreException) thrown).getErrorType())
			.isEqualTo(ErrorType.UNAUTHORIZED);
	}
}
