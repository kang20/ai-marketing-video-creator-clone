package kang20.ytcreator.api.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminCreditGrant;
import kang20.ytcreator.domain.admin.model.AdminCreditGrantResult;
import kang20.ytcreator.domain.admin.model.AdminCreditStatus;
import kang20.ytcreator.domain.admin.model.AdminCreditUsage;
import kang20.ytcreator.domain.admin.service.AdminCreditService;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.restdocs.request.ParameterDescriptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AdminCreditController.class)
class AdminCreditControllerTest extends ControllerTest {

	private static final String ADMIN_KEY = "X-Admin-Key";

	private static final String PRESENTED_KEY = "ytca_presentedKey0000000000000000000000000000000";

	private static final String PATH = "/api/v1/admin/users/{userId}/credits";

	private static final Long USER_ID = 42L;

	private static final AdminAccount OPERATOR = new AdminAccount(3L, "partner", AdminGrade.OPERATOR);

	private static final String GRANT_ID = "admin-grant-5f0c2a0e-7d1b-4f43-9a55-2c3c1c9e0b11";

	@MockitoBean
	private AdminCreditService adminCreditService;

	@BeforeEach
	void grantOperator() {
		when(adminAccessService.authenticate(any(), any(), any())).thenReturn(AdminAccess.granted(OPERATOR));
		when(adminAccessService.isPermitted(any(), any())).thenReturn(true);
	}

	@Test
	@Verification({"admin-044", "admin-045", "admin-066"})
	@DisplayName("횟수권을 조회하면 잔고 · 지급 이력 · 이용 기록을 돌려준다")
	void 횟수권을_조회한다() throws Exception {
		when(adminCreditService.find(USER_ID)).thenReturn(new AdminCreditStatus(6L,
			List.of(
				new AdminCreditGrant(GRANT_ID, CreditGrantType.MANUAL, OPERATOR.id(), 4L, 6L,
					LocalDateTime.of(2026, 11, 13, 10, 0)),
				new AdminCreditGrant("13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0", CreditGrantType.ORDER, null, 3L, 4L,
					LocalDateTime.of(2026, 11, 12, 18, 0)),
				new AdminCreditGrant("signup-grant-0b6c6f1e-3a52-4d0e-9a3e-0f3a6b1d2c44", CreditGrantType.SIGNUP, null,
					0L, 3L, LocalDateTime.of(2026, 11, 12, 9, 0))),
			List.of(new AdminCreditUsage(1001L, UsageState.CONFIRMED, LocalDateTime.of(2026, 11, 12, 19, 0)))));

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get(PATH, USER_ID)
			.header(ADMIN_KEY, PRESENTED_KEY));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.balance").value(6))
			.andExpect(jsonPath("$.data.grants[0].type").value("MANUAL"))
			.andExpect(jsonPath("$.data.grants[0].adminAccountId").value(OPERATOR.id()))
			.andExpect(jsonPath("$.data.grants[1].adminAccountId").isEmpty())
			.andExpect(jsonPath("$.data.grants[2].type").value("SIGNUP"))
			.andExpect(jsonPath("$.data.grants[2].adminAccountId").isEmpty())
			.andDo(document("admin-credit-find",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(AdminAccountControllerTest.adminKeyHeader()),
				pathParameters(userIdParameter()),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.balance").description("지금 횟수권 잔고"),
					fieldWithPath("data.grants[]").description("지급 이력 — 최근 것부터 50건까지"),
					fieldWithPath("data.grants[].orderId").description("주문 지급이면 주문 식별자, 수동 지급이면 서버가 만든 지급 식별자(<code>admin-grant-</code>), 가입 지급이면 서버가 만든 가입 지급 식별자(<code>signup-grant-</code>)"),
					fieldWithPath("data.grants[].type").type(JsonFieldType.STRING).optional()
						.description("<code>ORDER</code> 주문 지급 · <code>MANUAL</code> 운영자 수동 지급 · <code>SIGNUP</code> 가입 지급."
							+ " 배포 전환 중 이전 버전이 남긴 행은 지급 종류 채우기 전까지 null 이다"),
					fieldWithPath("data.grants[].adminAccountId").type(JsonFieldType.NUMBER).optional()
						.description("수동 지급한 운영자 계정 번호. 주문 지급 · 가입 지급이면 null"),
					fieldWithPath("data.grants[].beforeBalance").description("지급 전 잔고"),
					fieldWithPath("data.grants[].afterBalance").description("지급 후 잔고"),
					fieldWithPath("data.grants[].grantedAt").description("지급 시각"),
					fieldWithPath("data.usages[]").description("횟수권 이용 기록 — 최근 것부터 50건까지"),
					fieldWithPath("data.usages[].usageKey").description("이용 키"),
					fieldWithPath("data.usages[].state").description("<code>RESERVED</code> · <code>CONFIRMED</code> · <code>RELEASED</code>"),
					fieldWithPath("data.usages[].reservedAt").description("이용 예약 시각"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("admin-047")
	@DisplayName("수동 지급하면 지급 식별자와 지급 후 잔고를 돌려준다")
	void 수동_지급한다() throws Exception {
		when(adminCreditService.grant(OPERATOR, USER_ID, 2)).thenReturn(new AdminCreditGrantResult(GRANT_ID, 5L));

		ResultActions result = grant("{\"count\":2,\"reason\":\"장애 보상\"}");

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.grantId").value(GRANT_ID))
			.andExpect(jsonPath("$.data.balance").value(5))
			.andDo(document("admin-credit-grant",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(AdminAccountControllerTest.adminKeyHeader()),
				pathParameters(userIdParameter()),
				requestFields(
					fieldWithPath("count").description("지급 개수 — 1 이상 10 이하. 벗어나면 400 COMMON_001"),
					AdminAccountControllerTest.reasonField()),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.grantId").description("서버가 만든 지급 식별자 — 지급 이력의 주문 식별자 자리에 남는다. 요청마다 새로 만든다"),
					fieldWithPath("data.balance").description("지급 후 잔고"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("admin-049")
	@DisplayName("없는 사용자에게 수동 지급하면 404 ADMIN_003 이다")
	void 없는_사용자에게_수동_지급하면_404_다() throws Exception {
		when(adminCreditService.grant(eq(OPERATOR), eq(USER_ID), anyInt()))
			.thenThrow(new CoreException(ErrorType.ADMIN_USER_NOT_FOUND));

		ResultActions result = grant("{\"count\":1,\"reason\":\"장애 보상\"}");

		result.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("ADMIN_003"));
	}

	@Test
	@Verification("admin-062")
	@DisplayName("범위를 벗어난 개수로 수동 지급하면 400 COMMON_001 이다")
	void 범위를_벗어난_개수는_400_이다() throws Exception {
		when(adminCreditService.grant(OPERATOR, USER_ID, 11)).thenThrow(new CoreException(ErrorType.INVALID_REQUEST));

		ResultActions result = grant("{\"count\":11,\"reason\":\"장애 보상\"}");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"))
			.andDo(document("admin-credit-grant-fail-count",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(AdminAccountControllerTest.errorFields("COMMON_001 — 지급 개수가 1 미만이거나 10 초과다. 아무것도 바뀌지 않는다"))));
	}

	@Test
	@Verification("admin-062")
	@DisplayName("개수 없이 수동 지급하면 400 이고 지급하지 않는다")
	void 개수가_없으면_400_이다() throws Exception {
		ResultActions result = grant("{\"reason\":\"장애 보상\"}");

		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(adminCreditService);
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 수동 지급하면 400 이고 지급하지 않는다")
	void 사유_없는_수동_지급은_400_이다() throws Exception {
		ResultActions result = grant("{\"count\":1}");

		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(adminCreditService);
	}

	private ResultActions grant(String body) throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.post(PATH, USER_ID)
			.header(ADMIN_KEY, PRESENTED_KEY)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	static ParameterDescriptor userIdParameter() {
		return parameterWithName("userId").description("대상 사용자 식별자. 없는 사용자면 404 ADMIN_003");
	}
}
