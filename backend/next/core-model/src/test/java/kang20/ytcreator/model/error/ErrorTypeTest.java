package kang20.ytcreator.model.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ErrorTypeTest {

	@Test
	@Verification("global-004")
	@DisplayName("code 는 유일하다 — 겹치면 프론트가 두 사유를 한 분기로 처리한다")
	void 코드는_유일하다() {
		List<String> codes = Arrays.stream(ErrorType.values()).map(ErrorType::getCode).toList();

		assertThat(codes).doesNotHaveDuplicates();
	}

	@Test
	@Verification("global-017")
	@DisplayName("클라이언트 잘못(4xx)은 ERROR 로 찍지 않는다 — 오타 하나가 알림을 울리면 알림이 소음이 된다")
	void 사xx_는_ERROR_가_아니다() {
		List<ErrorType> clientErrors = Arrays.stream(ErrorType.values())
			.filter(ErrorTypeTest::isClientError)
			.toList();

		assertThat(clientErrors).extracting(ErrorType::getLogLevel).doesNotContain(LogLevel.ERROR);
	}

	@Test
	@Verification("global-018")
	@DisplayName("서버 잘못(5xx)은 ERROR 로 찍는다 — 놓치면 장애가 조용히 지나간다")
	void 오xx_는_ERROR_다() {
		List<ErrorType> serverErrors = Arrays.stream(ErrorType.values())
			.filter(ErrorTypeTest::isServerError)
			.toList();

		assertThat(serverErrors).extracting(ErrorType::getLogLevel).containsOnly(LogLevel.ERROR);
	}

	@Test
	@DisplayName("상수 이름과 code 는 별개다 — code 는 프론트 계약이라 이름을 고쳐도 따라 바뀌면 안 된다")
	void 이름과_코드는_별개다() {
		assertThat(ErrorType.INVALID_REQUEST.getCode()).isEqualTo("COMMON_001");
		assertThat(ErrorType.INTERNAL_ERROR.getCode()).isEqualTo("COMMON_002");
		assertThat(ErrorType.NOT_FOUND.getCode()).isEqualTo("COMMON_004");
		assertThat(ErrorType.METHOD_NOT_ALLOWED.getCode()).isEqualTo("COMMON_005");
		assertThat(ErrorType.UNAUTHORIZED.getCode()).isEqualTo("AUTH_001");
		assertThat(ErrorType.INVALID_TOKEN.getCode()).isEqualTo("AUTH_002");
		assertThat(ErrorType.FORBIDDEN.getCode()).isEqualTo("AUTH_003");
		assertThat(ErrorType.TOKEN_EXPIRED.getCode()).isEqualTo("AUTH_004");
		assertThat(ErrorType.INVALID_REFRESH_TOKEN.getCode()).isEqualTo("AUTH_005");
	}

	@Test
	@DisplayName("운영자 인증 · 계정 오류 code 는 정해진 값이다")
	void 운영자_오류_코드는_정해진_값이다() {
		assertThat(ErrorType.TOO_MANY_AUTH_FAILURES.getCode()).isEqualTo("AUTH_006");
		assertThat(ErrorType.ADMIN_LAST_MASTER.getCode()).isEqualTo("ADMIN_001");
		assertThat(ErrorType.ADMIN_ACCOUNT_NOT_FOUND.getCode()).isEqualTo("ADMIN_002");
	}

	@Test
	@DisplayName("운영자가 찾는 사용자가 없으면 404 ADMIN_003 이다")
	void 운영자가_찾는_사용자가_없으면_ADMIN_003_이다() {
		ErrorType type = ErrorType.ADMIN_USER_NOT_FOUND;

		assertThat(type).extracting(ErrorType::getStatus, ErrorType::getCode).containsExactly(404, "ADMIN_003");
	}

	@Test
	@DisplayName("결제 code 는 현행 계약 값 그대로다")
	void 결제_코드는_현행_값이다() {
		assertThat(ErrorType.PAYMENT_IN_PROGRESS.getCode()).isEqualTo("PAY_002");
		assertThat(ErrorType.PAYMENT_NOT_COMPLETED.getCode()).isEqualTo("PAY_003");
		assertThat(ErrorType.ORDER_NOT_FOUND.getCode()).isEqualTo("PAY_004");
		assertThat(ErrorType.ORDER_OWNED_BY_OTHER.getCode()).isEqualTo("PAY_005");
		assertThat(ErrorType.PAYMENT_UNVERIFIED.getCode()).isEqualTo("PAY_006");
	}

	@Test
	@DisplayName("결제 오류의 상태는 현행 계약 값 그대로다")
	void 결제_상태는_현행_값이다() {
		assertThat(ErrorType.PAYMENT_IN_PROGRESS.getStatus()).isEqualTo(409);
		assertThat(ErrorType.PAYMENT_NOT_COMPLETED.getStatus()).isEqualTo(409);
		assertThat(ErrorType.ORDER_NOT_FOUND.getStatus()).isEqualTo(404);
		assertThat(ErrorType.ORDER_OWNED_BY_OTHER.getStatus()).isEqualTo(409);
		assertThat(ErrorType.PAYMENT_UNVERIFIED.getStatus()).isEqualTo(502);
	}

	@Test
	@Verification("entitlement-006")
	@DisplayName("이용권 거부는 현행 계약 값 그대로 403 PAY_001 이다")
	void 이용권_거부는_PAY_001_이다() {
		ErrorType type = ErrorType.ENTITLEMENT_UNAVAILABLE;

		assertThat(type).extracting(ErrorType::getStatus, ErrorType::getCode).containsExactly(403, "PAY_001");
	}

	@Test
	@Verification("entitlement-011")
	@DisplayName("구독 상태 미확인 거부는 현행 계약 값 그대로 403 PAY_007 이다")
	void 구독_상태_미확인_거부는_PAY_007_이다() {
		ErrorType type = ErrorType.ENTITLEMENT_SUBSCRIPTION_STALE;

		assertThat(type).extracting(ErrorType::getStatus, ErrorType::getCode).containsExactly(403, "PAY_007");
	}

	@Test
	@DisplayName("없는 작업은 현행 계약 값 그대로 404 SUBTITLE_001 이다")
	void 없는_작업은_SUBTITLE_001_이다() {
		ErrorType type = ErrorType.JOB_NOT_FOUND;

		assertThat(type).extracting(ErrorType::getStatus, ErrorType::getCode).containsExactly(404, "SUBTITLE_001");
	}

	@Test
	@Verification({"subtitle-017", "tts-010"})
	@DisplayName("상태가 맞지 않는 작업 요청은 409 JOB_002 다")
	void 상태_불일치는_JOB_002_다() {
		ErrorType type = ErrorType.JOB_STATE_MISMATCH;

		assertThat(type).extracting(ErrorType::getStatus, ErrorType::getCode).containsExactly(409, "JOB_002");
	}

	@Test
	@DisplayName("작업 오류 메시지에 저장소 위치와 링크가 실리지 않는다")
	void 작업_오류_메시지에_위치가_없다() {
		List<ErrorType> jobErrors = List.of(ErrorType.JOB_NOT_FOUND, ErrorType.JOB_STATE_MISMATCH);

		assertThat(jobErrors).extracting(ErrorType::getMessage)
			.allSatisfy(message -> assertThat(message).doesNotContain("jobs/", "http"));
	}

	@Test
	@DisplayName("401 이 네 종류인 것은 프론트 행동이 갈리기 때문이다 — 만료만 refresh 후 재시도, 나머지는 재로그인")
	void 인증_실패는_상태가_같고_코드가_다르다() {
		List<ErrorType> authenticationFailures = List.of(ErrorType.UNAUTHORIZED, ErrorType.INVALID_TOKEN,
			ErrorType.TOKEN_EXPIRED, ErrorType.INVALID_REFRESH_TOKEN);

		assertThat(authenticationFailures).extracting(ErrorType::getStatus).containsOnly(401);
	}

	@Test
	@DisplayName("권한 부족은 401 이 아니라 403 이다")
	void 권한_부족은_403_이다() {
		int status = ErrorType.FORBIDDEN.getStatus();

		assertThat(status).isEqualTo(403);
	}

	private static boolean isClientError(ErrorType type) {
		return type.getStatus() >= 400 && type.getStatus() <= 499;
	}

	private static boolean isServerError(ErrorType type) {
		return type.getStatus() >= 500 && type.getStatus() <= 599;
	}
}
