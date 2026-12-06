package kang20.ytcreator.model.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
@RequiredArgsConstructor
@Getter
public enum ErrorType {

	INVALID_REQUEST(400, "COMMON_001", "유효하지 않은 입력값입니다.", LogLevel.INFO),
	INTERNAL_ERROR(500, "COMMON_002", "서버 내부 오류가 발생했습니다.", LogLevel.ERROR),
	NOT_FOUND(404, "COMMON_004", "요청한 경로를 찾을 수 없습니다.", LogLevel.WARN),
	METHOD_NOT_ALLOWED(405, "COMMON_005", "허용되지 않은 요청 방식입니다.", LogLevel.WARN),

	UNAUTHORIZED(401, "AUTH_001", "인증이 필요합니다.", LogLevel.INFO),
	INVALID_TOKEN(401, "AUTH_002", "유효하지 않은 인증 정보입니다.", LogLevel.INFO),
	FORBIDDEN(403, "AUTH_003", "접근 권한이 없습니다.", LogLevel.INFO),
	TOKEN_EXPIRED(401, "AUTH_004", "만료된 인증 정보입니다.", LogLevel.INFO),
	INVALID_REFRESH_TOKEN(401, "AUTH_005", "유효하지 않은 갱신 토큰입니다.", LogLevel.INFO),
	TOO_MANY_AUTH_FAILURES(429, "AUTH_006", "인증 실패가 많아 잠시 요청을 받을 수 없습니다.", LogLevel.WARN),
	INVALID_AUTH_CODE(401, "AUTH_007", "유효하지 않은 인증 코드입니다.", LogLevel.INFO),
	AUTH_CODE_EXCHANGE_UNAVAILABLE(503, "AUTH_008", "지금은 로그인할 수 없습니다. 잠시 후 다시 시도해 주세요.", LogLevel.ERROR),
	UNKNOWN_ANONYMOUS_KEY(401, "AUTH_009", "등록되지 않은 사용자입니다.", LogLevel.INFO),

	ADMIN_LAST_MASTER(409, "ADMIN_001", "마지막 남은 MASTER 는 폐기하거나 등급을 바꿀 수 없습니다.", LogLevel.INFO),
	ADMIN_ACCOUNT_NOT_FOUND(404, "ADMIN_002", "운영자 계정을 찾을 수 없습니다.", LogLevel.WARN),
	ADMIN_USER_NOT_FOUND(404, "ADMIN_003", "사용자를 찾을 수 없습니다.", LogLevel.INFO),

	ENTITLEMENT_UNAVAILABLE(403, "PAY_001", "이용 가능한 이용권이 없습니다.", LogLevel.INFO),
	PAYMENT_IN_PROGRESS(409, "PAY_002", "결제가 아직 확정되지 않았습니다.", LogLevel.INFO),
	PAYMENT_NOT_COMPLETED(409, "PAY_003", "결제가 완료되지 않은 주문입니다.", LogLevel.INFO),
	ORDER_NOT_FOUND(404, "PAY_004", "주문을 찾을 수 없습니다.", LogLevel.WARN),
	ORDER_OWNED_BY_OTHER(409, "PAY_005", "다른 사용자에게 귀속된 주문입니다.", LogLevel.WARN),
	PAYMENT_UNVERIFIED(502, "PAY_006", "결제 정보를 확인하지 못했습니다.", LogLevel.ERROR),
	ENTITLEMENT_SUBSCRIPTION_STALE(403, "PAY_007", "구독 상태 확인이 필요합니다.", LogLevel.INFO),

	JOB_NOT_FOUND(404, "SUBTITLE_001", "작업을 찾을 수 없습니다.", LogLevel.WARN),
	JOB_STATE_MISMATCH(409, "JOB_002", "지금 상태에서는 처리할 수 없는 요청입니다.", LogLevel.INFO),
	;

	private final int status;
	private final String code;
	private final String message;
	private final LogLevel logLevel;
}
