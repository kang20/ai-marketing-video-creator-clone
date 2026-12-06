package kang20.ytcreator.model.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CoreExceptionTest {

	@Test
	@DisplayName("메시지는 ErrorType 이 정한다 — 던지는 자리마다 문구를 지으면 같은 사유가 여러 문구로 나간다")
	void 메시지는_타입이_정한다() {
		CoreException e = new CoreException(ErrorType.UNAUTHORIZED);

		assertThat(e.getMessage()).isEqualTo(ErrorType.UNAUTHORIZED.getMessage());
	}

	@Test
	@DisplayName("예외는 자신을 만든 ErrorType 을 들고 간다")
	void 타입을_들고_간다() {
		CoreException e = new CoreException(ErrorType.UNAUTHORIZED);

		assertThat(e.getErrorType()).isEqualTo(ErrorType.UNAUTHORIZED);
	}

	@Test
	@DisplayName("덧붙일 값 없이 만들면 data 는 null 이다")
	void 부가정보가_없으면_null_이다() {
		CoreException e = new CoreException(ErrorType.UNAUTHORIZED);

		assertThat(e.getData()).isNull();
	}

	@Test
	@DisplayName("덧붙일 값은 data 로 들고 간다")
	void 부가정보를_들고_간다() {
		CoreException e = new CoreException(ErrorType.INVALID_REQUEST, "startAt");

		assertThat(e.getData()).isEqualTo("startAt");
	}

	@Test
	@DisplayName("재시도 시간은 RetryAfter 로 실어 data 로 들고 간다")
	void 재시도_시간을_들고_간다() {
		CoreException e = new CoreException(ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE, new RetryAfter(30));

		assertThat(e.getData()).isEqualTo(new RetryAfter(30));
	}
}
