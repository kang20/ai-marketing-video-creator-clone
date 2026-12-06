package kang20.ytcreator.model.job;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FailureExceptionTest {

	@Test
	@Verification("job-039")
	@DisplayName("실패 예외 목록은 처리 시간 초과 · 재요청 한도 소진 · 워커 처리 실패 · 사용자 응답 없음 넷이다")
	void 실패_예외는_넷이다() {
		FailureException[] exceptions = FailureException.values();

		assertThat(exceptions).containsExactly(
			FailureException.PROCESSING_TIMEOUT,
			FailureException.REDISPATCH_EXHAUSTED,
			FailureException.WORK_FAILED,
			FailureException.NO_USER_RESPONSE);
	}

	@Test
	@Verification("job-039")
	@DisplayName("처리 시간 초과는 서버 귀책이다")
	void 처리_시간_초과는_서버_귀책이다() {
		Fault fault = FailureException.PROCESSING_TIMEOUT.getFault();

		assertThat(fault).isEqualTo(Fault.SERVER_FAULT);
	}

	@Test
	@Verification("job-039")
	@DisplayName("재요청 한도 소진은 서버 귀책이다")
	void 재요청_한도_소진은_서버_귀책이다() {
		Fault fault = FailureException.REDISPATCH_EXHAUSTED.getFault();

		assertThat(fault).isEqualTo(Fault.SERVER_FAULT);
	}

	@Test
	@Verification("job-039")
	@DisplayName("워커 처리 실패는 서버 귀책이다")
	void 워커_처리_실패는_서버_귀책이다() {
		Fault fault = FailureException.WORK_FAILED.getFault();

		assertThat(fault).isEqualTo(Fault.SERVER_FAULT);
	}

	@Test
	@Verification("job-039")
	@DisplayName("사용자 응답 없음은 방치다")
	void 사용자_응답_없음은_방치다() {
		Fault fault = FailureException.NO_USER_RESPONSE.getFault();

		assertThat(fault).isEqualTo(Fault.ABANDONED);
	}
}
