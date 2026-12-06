package kang20.ytcreator.api.support.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.service.AdminAccessService;
import kang20.ytcreator.domain.admin.service.AdminAuditRecorder;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(OutputCaptureExtension.class)
class AdminKeyAuthenticationFilterTest {

	private static final String KEY = "ytca_presentedKeyForAuditFailure00000000000000";

	private final AdminAccessService accessService = mock(AdminAccessService.class);

	private final AdminAuditRecorder auditRecorder = mock(AdminAuditRecorder.class);

	private final AdminKeyAuthenticationFilter filter =
		new AdminKeyAuthenticationFilter(accessService, auditRecorder, JsonMapper.builder().build());

	private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/accounts");

	private final MockHttpServletResponse response = new MockHttpServletResponse();

	@BeforeEach
	void failAudit() {
		request.addHeader(AdminKeyAuthenticationFilter.ADMIN_KEY_HEADER, KEY);
		doThrow(new IllegalStateException("저장소 장애")).when(auditRecorder).record(any());
	}

	@Test
	@DisplayName("감사 저장이 실패해도 처리된 운영자 요청의 응답은 바뀌지 않는다")
	void 감사_실패에도_처리_결과는_그대로다() throws Exception {
		when(accessService.authenticate(any(), any(), any()))
			.thenReturn(AdminAccess.granted(new AdminAccount(1L, "kang", AdminGrade.MASTER)));
		response.setStatus(204);

		filter.doFilter(request, response, new MockFilterChain());

		assertThat(response.getStatus()).isEqualTo(204);
	}

	@Test
	@Verification("admin-009")
	@DisplayName("감사 저장 실패는 로그로 남고 그 로그에 키 원문이 없다")
	void 감사_실패_로그에_키가_없다(CapturedOutput output) throws Exception {
		when(accessService.authenticate(any(), any(), any()))
			.thenReturn(AdminAccess.granted(new AdminAccount(1L, "kang", AdminGrade.MASTER)));

		filter.doFilter(request, response, new MockFilterChain());

		assertThat(output.getAll()).contains("[admin] 감사 기록을 남기지 못했다").doesNotContain(KEY);
	}

	@Test
	@Verification("admin-034")
	@DisplayName("키 인증에 실패한 요청은 감사 저장을 부르지 않는다")
	void 인증_실패는_감사_저장을_부르지_않는다() throws Exception {
		when(accessService.authenticate(any(), any(), any())).thenReturn(AdminAccess.unauthenticated());

		filter.doFilter(request, response, new MockFilterChain());

		verifyNoInteractions(auditRecorder);
	}

	@Test
	@Verification("admin-034")
	@DisplayName("실패 제한으로 거부된 요청은 감사 저장을 부르지 않는다")
	void 실패_제한은_감사_저장을_부르지_않는다() throws Exception {
		when(accessService.authenticate(any(), any(), any())).thenReturn(AdminAccess.blocked());

		filter.doFilter(request, response, new MockFilterChain());

		verifyNoInteractions(auditRecorder);
	}
}
