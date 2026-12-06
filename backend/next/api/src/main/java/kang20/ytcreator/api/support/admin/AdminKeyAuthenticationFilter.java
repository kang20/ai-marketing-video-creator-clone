package kang20.ytcreator.api.support.admin;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccessDecision;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminAuditRecord;
import kang20.ytcreator.domain.admin.service.AdminAccessService;
import kang20.ytcreator.domain.admin.service.AdminAuditRecorder;
import kang20.ytcreator.model.admin.AdminAuditResult;
import kang20.ytcreator.model.error.ErrorType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminKeyAuthenticationFilter extends OncePerRequestFilter {

	public static final String ADMIN_KEY_HEADER = "X-Admin-Key";

	private final AdminAccessService accessService;

	private final AdminAuditRecorder auditRecorder;

	private final ObjectMapper objectMapper;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		LocalDateTime now = LocalDateTime.now();
		AdminAccess access = accessService.authenticate(request.getHeader(ADMIN_KEY_HEADER),
			request.getRemoteAddr(), now);

		if (!access.isGranted()) {
			reject(response, access.decision() == AdminAccessDecision.BLOCKED
				? ErrorType.TOO_MANY_AUTH_FAILURES : ErrorType.UNAUTHORIZED);
			return;
		}

		AdminAccount account = access.account();
		request.setAttribute(AdminRequestAttributes.ACCOUNT, account);
		try {
			filterChain.doFilter(request, response);
		} finally {
			int status = response.getStatus();
			record(request, account.id(), resultOf(request, status), status, now);
		}
	}

	private void reject(HttpServletResponse response, ErrorType denial) throws IOException {
		response.setStatus(denial.getStatus());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getWriter(), ApiResponse.error(denial));
	}

	private void record(HttpServletRequest request, Long accountId, AdminAuditResult result, int status,
			LocalDateTime requestedAt) {
		try {
			auditRecorder.record(auditOf(request, accountId, result, status, requestedAt));
		} catch (RuntimeException e) {
			log.error("[admin] 감사 기록을 남기지 못했다 — 응답은 그대로 보낸다. path={}, result={}, status={}",
				request.getRequestURI(), result, status, e);
		}
	}

	private static AdminAuditRecord auditOf(HttpServletRequest request, Long accountId, AdminAuditResult result,
			int status, LocalDateTime requestedAt) {
		return AdminAuditRecord.builder()
			.accountId(accountId)
			.feature((String) request.getAttribute(AdminRequestAttributes.FEATURE))
			.target(targetOf(request))
			.requestPath(request.getRequestURI())
			.result(result)
			.httpStatus(status)
			.reason((String) request.getAttribute(AdminRequestAttributes.REASON))
			.clientIp(request.getRemoteAddr())
			.requestedAt(requestedAt)
			.build();
	}

	private static AdminAuditResult resultOf(HttpServletRequest request, int status) {
		if (request.getAttribute(AdminRequestAttributes.FORBIDDEN) != null) {
			return AdminAuditResult.FORBIDDEN;
		}
		return status < 400 ? AdminAuditResult.SUCCESS : AdminAuditResult.FAILED;
	}

	private static String targetOf(HttpServletRequest request) {
		String target = Stream.of(
				(String) request.getAttribute(AdminRequestAttributes.RESULT_TARGET),
				pathVariablesOf(request),
				(String) request.getAttribute(AdminRequestAttributes.DETAIL))
			.filter(Objects::nonNull)
			.collect(Collectors.joining(", "));
		return target.isEmpty() ? null : target;
	}

	private static String pathVariablesOf(HttpServletRequest request) {
		if (!(request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables)
				|| variables.isEmpty()) {
			return null;
		}
		return variables.entrySet().stream()
			.map(variable -> variable.getKey() + "=" + variable.getValue())
			.sorted()
			.collect(Collectors.joining(", "));
	}
}
