package kang20.ytcreator.api.support.response;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.api.support.error.ErrorMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ApiResponseTest {

	private static final String DETAIL = "제목은 비울 수 없습니다.";

	@Test
	@DisplayName("본문 없는 성공도 봉투를 쓴다 — 빈 응답만 모양이 다르면 프론트가 두 벌로 분기한다")
	void 본문_없는_성공() {
		ApiResponse<Void> response = ApiResponse.success();

		assertSuccessEnvelope(response, null);
	}

	@Test
	@DisplayName("성공 본문은 data 안에 들어간다")
	void 성공_본문() {
		ApiResponse<String> response = ApiResponse.success("자막");

		assertSuccessEnvelope(response, "자막");
	}

	@Test
	@DisplayName("실패는 data 를 비우고 error 에 코드와 문구를 담는다")
	void 실패_본문() {
		ApiResponse<Void> response = ApiResponse.error(ErrorType.UNAUTHORIZED);

		assertThat(response.result()).isEqualTo(ResultType.ERROR);
		assertThat(response.data()).isNull();
		assertThat(response.error())
			.isEqualTo(new ErrorMessage("AUTH_001", ErrorType.UNAUTHORIZED.getMessage(), null));
	}

	@Test
	@DisplayName("실패에 덧붙일 값은 error.data 로 간다 — message 를 요청마다 바꾸면 문구가 계약이 된다")
	void 실패_부가정보() {
		ApiResponse<Void> response = ApiResponse.error(ErrorType.INVALID_REQUEST, DETAIL);

		assertThat(response.error())
			.isEqualTo(new ErrorMessage("COMMON_001", ErrorType.INVALID_REQUEST.getMessage(), DETAIL));
	}

	private void assertSuccessEnvelope(ApiResponse<?> response, Object expectedData) {
		assertThat(response.result()).isEqualTo(ResultType.SUCCESS);
		assertThat(response.data()).isEqualTo(expectedData);
		assertThat(response.error()).isNull();
	}
}
