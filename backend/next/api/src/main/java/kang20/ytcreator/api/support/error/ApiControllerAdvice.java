package kang20.ytcreator.api.support.error;

import lombok.extern.slf4j.Slf4j;
import jakarta.servlet.http.HttpServletRequest;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.error.RetryAfter;
import kang20.ytcreator.api.support.response.ApiResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
@Slf4j
public class ApiControllerAdvice {

	@ExceptionHandler(CoreException.class)
	public ResponseEntity<ApiResponse<Void>> handleCore(CoreException e) {
		ErrorType type = e.getErrorType();
		switch (type.getLogLevel()) {
			case ERROR -> log.error("[{}] {}", type.getCode(), e.getMessage(), e);
			case WARN -> log.warn("[{}] {}", type.getCode(), e.getMessage());
			default -> log.info("[{}] {}", type.getCode(), e.getMessage());
		}
		ResponseEntity.BodyBuilder response = ResponseEntity.status(type.getStatus());
		if (e.getData() instanceof RetryAfter retryAfter) {
			response.header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter.retryAfterSeconds()));
		}
		return response.body(ApiResponse.error(type, e.getData()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException e) {
		String detail = e.getBindingResult().getFieldErrors().stream()
			.findFirst()
			.map(error -> error.getDefaultMessage())
			.orElse(null);
		return respond(ErrorType.INVALID_REQUEST, detail);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException e) {
		log.info("[bad-request] 본문 파싱 실패: {}", e.getMessage());
		return respond(ErrorType.INVALID_REQUEST, null);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
		log.info("[bad-request] 경로·쿼리 변수 타입 불일치 — name={}", e.getName());
		return respond(ErrorType.INVALID_REQUEST, null);
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException e) {
		log.warn("[not-found] 매핑 없는 경로 — path={}", e.getResourcePath());
		return respond(ErrorType.NOT_FOUND, null);
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
		log.warn("[method-not-allowed] {} — 지원 {}", e.getMethod(), e.getSupportedHttpMethods());
		return respond(ErrorType.METHOD_NOT_ALLOWED, null);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException e) {
		log.info("[{}] {}", ErrorType.FORBIDDEN.getCode(), e.getMessage());
		return respond(ErrorType.FORBIDDEN, null);
	}

	@ExceptionHandler(NullPointerException.class)
	public ResponseEntity<ApiResponse<Void>> handleInvariantViolation(NullPointerException e, HttpServletRequest request) {
		log.error("[invariant] null 이 도달하면 안 되는 자리에 도달했다. {} {} — {}",
			request.getMethod(), request.getRequestURI(), e.getMessage(), e);
		return respond(ErrorType.INTERNAL_ERROR, null);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception e, HttpServletRequest request) {
		if (e instanceof org.springframework.web.ErrorResponse spring && spring.getStatusCode().is4xxClientError()) {
			log.warn("[bad-request] {} {} — {} {}", request.getMethod(), request.getRequestURI(),
				spring.getStatusCode().value(), e.getClass().getSimpleName());
			return ResponseEntity.status(spring.getStatusCode())
				.body(ApiResponse.error(ErrorType.INVALID_REQUEST));
		}
		log.error("[unexpected] 처리되지 않은 예외. {} {}", request.getMethod(), request.getRequestURI(), e);
		return respond(ErrorType.INTERNAL_ERROR, null);
	}

	private ResponseEntity<ApiResponse<Void>> respond(ErrorType type, Object data) {
		return ResponseEntity.status(type.getStatus()).body(ApiResponse.error(type, data));
	}
}
