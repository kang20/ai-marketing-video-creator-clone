package kang20.ytcreator.api.support.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.lang.reflect.Type;
import java.util.List;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class AdminReasonAdviceTest {

	private final AdminReasonAdvice advice = new AdminReasonAdvice();

	private final MockHttpServletRequest request = new MockHttpServletRequest();

	@BeforeEach
	void bind() {
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
	}

	@AfterEach
	void clear() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	@DisplayName("사유를 담은 운영자 요청 본문만 다룬다")
	void 사유를_담은_본문을_다룬다() {
		boolean supported = advice.supports(null, Reasoned.class, null);

		assertThat(supported).isTrue();
	}

	@Test
	@DisplayName("사유가 없는 본문은 다루지 않는다")
	void 사유가_없는_본문은_다루지_않는다() {
		boolean supported = advice.supports(null, String.class, null);

		assertThat(supported).isFalse();
	}

	@Test
	@DisplayName("제네릭 본문은 다루지 않는다")
	void 제네릭_본문은_다루지_않는다() {
		Type generic = new ParameterizedTypeReference<List<Reasoned>>() { }.getType();

		boolean supported = advice.supports(null, generic, null);

		assertThat(supported).isFalse();
	}

	@Test
	@DisplayName("읽은 본문의 사유와 감사용 세부를 요청에 남긴다")
	void 사유와_세부를_요청에_남긴다() {
		advice.afterBodyRead(new Reasoned("퇴사"), null, null, Reasoned.class, null);

		assertThat(request.getAttribute(AdminRequestAttributes.REASON)).isEqualTo("퇴사");
		assertThat(request.getAttribute(AdminRequestAttributes.DETAIL)).isEqualTo("detail");
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유가 없거나 공백이면 본문을 읽는 단계에서 COMMON_001 로 거부한다")
	void 빈_사유는_거부한다() {
		assertInvalid(() -> advice.afterBodyRead(new Reasoned(null), null, null, Reasoned.class, null));
		assertInvalid(() -> advice.afterBodyRead(new Reasoned("  "), null, null, Reasoned.class, null));
	}

	@Test
	@Verification("admin-023")
	@DisplayName("500자를 넘는 사유는 COMMON_001 로 거부한다")
	void 긴_사유는_거부한다() {
		ThrowingCallable read = () -> advice.afterBodyRead(new Reasoned("r".repeat(501)), null, null,
			Reasoned.class, null);

		assertInvalid(read);
	}

	@Test
	@DisplayName("세부를 정하지 않은 본문은 감사용 세부가 없다")
	void 세부가_없는_본문() {
		AdminReasonedRequest plain = () -> "사유";

		assertThat(plain.auditDetail()).isNull();
	}

	private static void assertInvalid(ThrowingCallable call) {
		Throwable thrown = catchThrowable(call);

		assertThat(thrown).isInstanceOf(CoreException.class);
		assertThat(((CoreException) thrown).getErrorType()).isEqualTo(ErrorType.INVALID_REQUEST);
	}

	private record Reasoned(String reason) implements AdminReasonedRequest {

		@Override
		public String auditDetail() {
			return "detail";
		}
	}
}
