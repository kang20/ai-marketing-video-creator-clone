package kang20.ytcreator.api.support.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class AdminArgumentResolverTest {

	private static final int ANNOTATED = 0;

	private static final int UNANNOTATED = 1;

	private static final int WRONG_TYPE = 2;

	private static final AdminAccount OPERATOR = new AdminAccount(3L, "partner", AdminGrade.OPERATOR);

	private final AdminArgumentResolver resolver = new AdminArgumentResolver();

	@Test
	@DisplayName("@CurrentAdmin 이 붙은 AdminAccount 파라미터만 지원한다")
	void CurrentAdmin_이_붙은_파라미터를_지원한다() throws Exception {
		MethodParameter annotated = parameter(ANNOTATED);

		boolean supported = resolver.supportsParameter(annotated);

		assertThat(supported).isTrue();
	}

	@Test
	@DisplayName("@CurrentAdmin 이 없는 AdminAccount 파라미터는 지원하지 않는다")
	void 어노테이션_없는_파라미터는_지원하지_않는다() throws Exception {
		MethodParameter unannotated = parameter(UNANNOTATED);

		boolean supported = resolver.supportsParameter(unannotated);

		assertThat(supported).isFalse();
	}

	@Test
	@DisplayName("@CurrentAdmin 이라도 AdminAccount 타입이 아니면 지원하지 않는다")
	void AdminAccount_가_아닌_타입은_지원하지_않는다() throws Exception {
		MethodParameter wrongType = parameter(WRONG_TYPE);

		boolean supported = resolver.supportsParameter(wrongType);

		assertThat(supported).isFalse();
	}

	@Test
	@DisplayName("키 인증 필터가 확정한 운영자를 주입한다")
	void 인증된_운영자를_주입한다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(AdminRequestAttributes.ACCOUNT, OPERATOR);

		AdminAccount account = resolver.resolveArgument(parameter(ANNOTATED), null, new ServletWebRequest(request), null);

		assertThat(account).isEqualTo(OPERATOR);
	}

	@Test
	@DisplayName("키 인증 필터를 거치지 않은 요청은 null 주입 대신 AUTH_001 로 드러낸다")
	void 인증된_운영자가_없으면_AUTH_001_이다() throws Exception {
		MethodParameter parameter = parameter(ANNOTATED);
		ServletWebRequest request = new ServletWebRequest(new MockHttpServletRequest());

		ThrowingCallable resolve = () -> resolver.resolveArgument(parameter, null, request, null);

		assertThatThrownBy(resolve)
			.isInstanceOf(CoreException.class)
			.extracting(thrown -> ((CoreException) thrown).getErrorType())
			.isEqualTo(ErrorType.UNAUTHORIZED);
	}

	@SuppressWarnings("unused")
	private static void probe(@CurrentAdmin AdminAccount annotated, AdminAccount unannotated,
			@CurrentAdmin Long wrongType) {
	}

	private static MethodParameter parameter(int index) throws NoSuchMethodException {
		Method method = AdminArgumentResolverTest.class
			.getDeclaredMethod("probe", AdminAccount.class, AdminAccount.class, Long.class);
		return new MethodParameter(method, index);
	}
}
