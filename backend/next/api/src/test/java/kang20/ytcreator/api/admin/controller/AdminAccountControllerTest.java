package kang20.ytcreator.api.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminAccountCreation;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.domain.admin.service.AdminAccountService;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.restdocs.headers.HeaderDescriptor;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.restdocs.request.ParameterDescriptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(AdminAccountController.class)
class AdminAccountControllerTest extends ControllerTest {

	private static final String ADMIN_KEY = "X-Admin-Key";

	private static final String PRESENTED_KEY = "ytca_presentedKey0000000000000000000000000000000";

	private static final String ISSUED_KEY = "ytca_7dQm2Xr9LkP4vNc8HsT1bYw6ZeJ3aUfG5hRiK0oSnVq";

	private static final Long ACCOUNT_ID = 2L;

	private static final AdminAccount MASTER = new AdminAccount(1L, "kang", AdminGrade.MASTER);

	@MockitoBean
	private AdminAccountService adminAccountService;

	@BeforeEach
	void grantMaster() {
		when(adminAccessService.authenticate(any(), any(), any())).thenReturn(AdminAccess.granted(MASTER));
		when(adminAccessService.isPermitted(any(), any())).thenReturn(true);
	}

	@Test
	@Verification("admin-001")
	@DisplayName("운영자 계정을 만들면 계정 번호와 키 원문을 돌려준다")
	void 운영자_계정을_만든다() throws Exception {
		when(adminAccountService.create(new AdminAccountCreation("partner", AdminGrade.OPERATOR)))
			.thenReturn(new AdminKeyIssueResult(ACCOUNT_ID, ISSUED_KEY));

		ResultActions result = perform(RestDocumentationRequestBuilders.post("/api/v1/admin/accounts"),
			"{\"name\":\"partner\",\"grade\":\"OPERATOR\",\"reason\":\"동료 합류\"}");

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.accountId").value(ACCOUNT_ID))
			.andExpect(jsonPath("$.data.key").value(ISSUED_KEY))
			.andDo(document("admin-account-create",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(adminKeyHeader()),
				requestFields(
					fieldWithPath("name").description("운영자 이름 — 감사 기록에서 누구인지 알아보는 표시. 50자 이하"),
					fieldWithPath("grade").description("등급 — <code>MASTER</code> · <code>OPERATOR</code>."
						+ " 새 OPERATOR 는 모든 기능이 꺼진 채 만들어진다"),
					reasonField()),
				responseFields(keyResponseFields())));
	}

	@Test
	@DisplayName("키를 다시 발급하면 새 키 원문을 돌려준다")
	void 키를_다시_발급한다() throws Exception {
		when(adminAccountService.reissueKey(ACCOUNT_ID)).thenReturn(new AdminKeyIssueResult(ACCOUNT_ID, ISSUED_KEY));

		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/key", ACCOUNT_ID),
			"{\"reason\":\"키 분실\"}");

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.key").value(ISSUED_KEY))
			.andDo(document("admin-account-key-reissue",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(adminKeyHeader()),
				pathParameters(accountIdParameter()),
				requestFields(reasonField()),
				responseFields(keyResponseFields())));
	}

	@Test
	@DisplayName("운영자 계정을 폐기하면 204 다")
	void 운영자_계정을_폐기한다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/revoke", ACCOUNT_ID),
			"{\"reason\":\"계약 종료\"}");

		result.andExpect(status().isNoContent())
			.andDo(document("admin-account-revoke",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(adminKeyHeader()),
				pathParameters(accountIdParameter()),
				requestFields(reasonField())));
		verify(adminAccountService).revoke(ACCOUNT_ID);
	}

	@Test
	@DisplayName("운영자 등급을 바꾸면 204 다")
	void 운영자_등급을_바꾼다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.put("/api/v1/admin/accounts/{accountId}/grade", ACCOUNT_ID),
			"{\"grade\":\"MASTER\",\"reason\":\"공동 운영\"}");

		result.andExpect(status().isNoContent())
			.andDo(document("admin-account-grade-change",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(adminKeyHeader()),
				pathParameters(accountIdParameter()),
				requestFields(
					fieldWithPath("grade").description("바꿀 등급 — <code>MASTER</code> · <code>OPERATOR</code>"),
					reasonField())));
		verify(adminAccountService).changeGrade(ACCOUNT_ID, AdminGrade.MASTER);
	}

	@Test
	@Verification("admin-030")
	@DisplayName("마지막 남은 MASTER 를 폐기하면 409 ADMIN_001 이다")
	void 마지막_MASTER_폐기는_409_다() throws Exception {
		doThrow(new CoreException(ErrorType.ADMIN_LAST_MASTER)).when(adminAccountService).revoke(MASTER.id());

		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/revoke", MASTER.id()),
			"{\"reason\":\"정리\"}");

		result.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ADMIN_001"))
			.andDo(document("admin-account-fail-last-master",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(errorFields("ADMIN_001 — 마지막 남은 MASTER 는 폐기하거나 OPERATOR 로 바꿀 수 없다"))));
	}

	@Test
	@DisplayName("없거나 폐기된 운영자 계정은 404 ADMIN_002 다")
	void 없는_계정은_404_다() throws Exception {
		doThrow(new CoreException(ErrorType.ADMIN_ACCOUNT_NOT_FOUND))
			.when(adminAccountService).changeGrade(eq(ACCOUNT_ID), any());

		ResultActions result = perform(
			RestDocumentationRequestBuilders.put("/api/v1/admin/accounts/{accountId}/grade", ACCOUNT_ID),
			"{\"grade\":\"OPERATOR\",\"reason\":\"조정\"}");

		result.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("ADMIN_002"))
			.andDo(document("admin-account-fail-not-found",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(errorFields("ADMIN_002 — 없는 계정이거나 이미 폐기된 계정이다"))));
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 운영자 계정을 폐기하면 400 COMMON_001 이고 폐기하지 않는다")
	void 사유_없는_폐기는_400_이다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/revoke", ACCOUNT_ID), "{}");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"))
			.andDo(document("admin-fail-no-reason",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(errorFields("COMMON_001 — 사유가 비었거나 500자를 넘는다. 본문을 읽는 단계에서 거부해 아무것도 바꾸지 않는다"))));
		verifyNoInteractions(adminAccountService);
	}

	@Test
	@Verification("admin-011")
	@DisplayName("운영자 키가 없거나 맞지 않으면 401 AUTH_001 이다")
	void 인증_실패는_401_이다() throws Exception {
		when(adminAccessService.authenticate(any(), any(), any())).thenReturn(AdminAccess.unauthenticated());

		ResultActions result = perform(RestDocumentationRequestBuilders.post("/api/v1/admin/accounts"),
			"{\"name\":\"partner\",\"grade\":\"OPERATOR\",\"reason\":\"동료 합류\"}");

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"))
			.andDo(document("admin-fail-unauthenticated",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(errorFields("AUTH_001 — 키가 없거나 · 맞지 않거나 · 폐기된 계정의 키다. 셋을 구분하지 않는다"))));
		verifyNoInteractions(adminAccountService);
	}

	@Test
	@Verification("admin-014")
	@DisplayName("기능 권한이 없는 운영자는 403 AUTH_003 이다")
	void 기능_권한이_없으면_403_이다() throws Exception {
		when(adminAccessService.authenticate(any(), any(), any()))
			.thenReturn(AdminAccess.granted(new AdminAccount(3L, "partner", AdminGrade.OPERATOR)));
		when(adminAccessService.isPermitted(any(), any())).thenReturn(false);

		ResultActions result = perform(RestDocumentationRequestBuilders.post("/api/v1/admin/accounts"),
			"{\"name\":\"partner\",\"grade\":\"OPERATOR\",\"reason\":\"동료 합류\"}");

		result.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_003"))
			.andDo(document("admin-fail-forbidden",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(errorFields("AUTH_003 — 인증은 됐지만 그 기능 권한이 없다"))));
		verifyNoInteractions(adminAccountService);
	}

	@Test
	@Verification("admin-015")
	@DisplayName("인증 실패가 많은 IP 의 요청은 429 AUTH_006 이다")
	void 실패_제한은_429_다() throws Exception {
		when(adminAccessService.authenticate(any(), any(), any())).thenReturn(AdminAccess.blocked());

		ResultActions result = perform(RestDocumentationRequestBuilders.post("/api/v1/admin/accounts"),
			"{\"name\":\"partner\",\"grade\":\"OPERATOR\",\"reason\":\"동료 합류\"}");

		result.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("AUTH_006"))
			.andDo(document("admin-fail-blocked",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(errorFields("AUTH_006 — 이 IP 에서 1분에 10회를 넘게 인증에 실패했다. 10분간 맞는 키도 거부한다"))));
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 운영자 계정을 만들면 400 이고 만들지 않는다")
	void 사유_없는_계정_생성은_400_이다() throws Exception {
		ResultActions result = perform(RestDocumentationRequestBuilders.post("/api/v1/admin/accounts"),
			"{\"name\":\"partner\",\"grade\":\"OPERATOR\",\"reason\":\"  \"}");

		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(adminAccountService);
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 키를 다시 발급하면 400 이고 발급하지 않는다")
	void 사유_없는_재발급은_400_이다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/key", ACCOUNT_ID), "{}");

		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(adminAccountService);
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 등급을 바꾸면 400 이고 바꾸지 않는다")
	void 사유_없는_등급_변경은_400_이다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.put("/api/v1/admin/accounts/{accountId}/grade", ACCOUNT_ID),
			"{\"grade\":\"MASTER\"}");

		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(adminAccountService);
	}

	@Test
	@DisplayName("사유가 500자 정각이면 받아들인다")
	void 오백자_사유는_통과한다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/revoke", ACCOUNT_ID),
			"{\"reason\":\"" + "r".repeat(500) + "\"}");

		result.andExpect(status().isNoContent());
		verify(adminAccountService).revoke(ACCOUNT_ID);
	}

	@Test
	@Verification("admin-023")
	@DisplayName("본문이 JSON null 이면 400 이고 바꾸지 않는다")
	void 본문이_null_이면_400_이다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/revoke", ACCOUNT_ID), "null");

		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(adminAccountService);
	}

	@Test
	@DisplayName("사유가 500자를 넘으면 400 이고 바꾸지 않는다")
	void 너무_긴_사유는_400_이다() throws Exception {
		ResultActions result = perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/accounts/{accountId}/revoke", ACCOUNT_ID),
			"{\"reason\":\"" + "r".repeat(501) + "\"}");

		result.andExpect(status().isBadRequest());
		verifyNoInteractions(adminAccountService);
	}

	private ResultActions perform(MockHttpServletRequestBuilder request, String body) throws Exception {
		return mockMvc.perform(request.header(ADMIN_KEY, PRESENTED_KEY)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	static HeaderDescriptor adminKeyHeader() {
		return headerWithName(ADMIN_KEY).description("운영자 키 원문. 이 헤더로만 받는다 — 쿼리 · 본문 · Authorization 은 받지 않는다");
	}

	static ParameterDescriptor accountIdParameter() {
		return parameterWithName("accountId").description("대상 운영자 계정 번호");
	}

	static FieldDescriptor reasonField() {
		return fieldWithPath("reason").description("사유 — 필수, 500자 이하. 감사 기록에 남는다. 비면 400 COMMON_001 이고 아무것도 바꾸지 않는다");
	}

	private static FieldDescriptor[] keyResponseFields() {
		return new FieldDescriptor[] {
			fieldWithPath("result").description("SUCCESS"),
			fieldWithPath("data.accountId").description("운영자 계정 번호"),
			fieldWithPath("data.key").description("운영자 키 원문 — <code>ytca_</code> 로 시작한다. 이 응답에서 한 번만 보여 주고 서버는 해시만 남긴다"),
			fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null")
		};
	}

	static FieldDescriptor[] errorFields(String code) {
		return new FieldDescriptor[] {
			fieldWithPath("result").description("ERROR"),
			fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
			fieldWithPath("error.code").description(code),
			fieldWithPath("error.message").description("안내 문구"),
			fieldWithPath("error.data").type(JsonFieldType.NULL).optional().description("부가 정보 — 없다")
		};
	}
}
