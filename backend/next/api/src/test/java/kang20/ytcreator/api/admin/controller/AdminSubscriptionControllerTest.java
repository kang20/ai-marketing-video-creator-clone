package kang20.ytcreator.api.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminSubscription;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionHistory;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionStatus;
import kang20.ytcreator.domain.admin.service.AdminSubscriptionService;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AdminSubscriptionController.class)
class AdminSubscriptionControllerTest extends ControllerTest {

	private static final String PATH = "/api/v1/admin/users/{userId}/subscriptions";

	private static final String ADMIN_KEY = "X-Admin-Key";

	private static final String PRESENTED_KEY = "ytca_presentedKey0000000000000000000000000000000";

	private static final Long USER_ID = 42L;

	private static final String ORDER_ID = "8a7f3c2e-1b4d-4e5f-9a6b-7c8d9e0f1a2b";

	@MockitoBean
	private AdminSubscriptionService adminSubscriptionService;

	@BeforeEach
	void grantOperator() {
		when(adminAccessService.authenticate(any(), any(), any()))
			.thenReturn(AdminAccess.granted(new AdminAccount(3L, "partner", AdminGrade.OPERATOR)));
		when(adminAccessService.isPermitted(any(), any())).thenReturn(true);
	}

	@Test
	@Verification({"admin-057", "admin-058"})
	@DisplayName("구독을 조회하면 계약 상태 · 만료 시각 · 자동 갱신 여부 · 마지막 웹훅 시각과 상태 변화 이력을 돌려준다")
	void 구독을_조회한다() throws Exception {
		when(adminSubscriptionService.find(USER_ID)).thenReturn(new AdminSubscriptionStatus(
			List.of(new AdminSubscription(ORDER_ID, SubscriptionStatus.IN_GRACE_PERIOD,
				LocalDateTime.of(2026, 12, 13, 0, 0), false, LocalDateTime.of(2026, 11, 20, 9, 30))),
			List.of(
				new AdminSubscriptionHistory(ORDER_ID, SubscriptionHistorySource.WEBHOOK, "PAYMENT_FAILED", "ACTIVE",
					"IN_GRACE_PERIOD", SubscriptionHistoryResult.APPLIED, LocalDateTime.of(2026, 11, 20, 9, 30),
					LocalDateTime.of(2026, 11, 20, 9, 30, 2)),
				new AdminSubscriptionHistory(ORDER_ID, SubscriptionHistorySource.WEBHOOK, "PURCHASED", null,
					"ACTIVE", SubscriptionHistoryResult.APPLIED, LocalDateTime.of(2026, 11, 13, 9, 0),
					LocalDateTime.of(2026, 11, 13, 9, 0, 1)))));

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get(PATH, USER_ID)
			.header(ADMIN_KEY, PRESENTED_KEY));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subscriptions[0].status").value("IN_GRACE_PERIOD"))
			.andExpect(jsonPath("$.data.histories[0].afterStatus").value("IN_GRACE_PERIOD"))
			.andDo(document("admin-subscription-find",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(AdminAccountControllerTest.adminKeyHeader()),
				pathParameters(AdminCreditControllerTest.userIdParameter()),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.subscriptions[]").description("구독 계약 — 최근 것부터. 구독이 없으면 빈 배열"),
					fieldWithPath("data.subscriptions[].orderId").description("구독 주문 식별자"),
					fieldWithPath("data.subscriptions[].status").description("계약 상태 — <code>ACTIVE</code> · <code>IN_GRACE_PERIOD</code> · <code>ON_HOLD</code> · <code>PAUSED</code> · <code>EXPIRED</code> · <code>REVOKED</code>. 서버가 받은 마지막 상태이고 토스에 묻지 않는다"),
					fieldWithPath("data.subscriptions[].expiresAt").description("만료 시각"),
					fieldWithPath("data.subscriptions[].autoRenew").description("자동 갱신 여부"),
					fieldWithPath("data.subscriptions[].lastWebhookOccurredAt").type(JsonFieldType.STRING).optional()
						.description("마지막으로 반영한 웹훅의 사건 시각. 받은 적이 없으면 null"),
					fieldWithPath("data.histories[]").description("구독 상태 변화 이력 — 이 사용자의 구독 주문 것만, 최근 것부터. 구독이 없으면 빈 배열"),
					fieldWithPath("data.histories[].orderId").description("구독 주문 식별자"),
					fieldWithPath("data.histories[].source").description("<code>WEBHOOK</code> 토스 웹훅 · <code>RECHECK</code> 클라이언트 재확인"),
					fieldWithPath("data.histories[].changeReason").type(JsonFieldType.STRING).optional()
						.description("웹훅의 변화 사유. 재확인이면 null"),
					fieldWithPath("data.histories[].beforeStatus").type(JsonFieldType.STRING).optional()
						.description("반영 전 상태. 처음 만든 계약이면 null"),
					fieldWithPath("data.histories[].afterStatus").description("반영 뒤 상태"),
					fieldWithPath("data.histories[].result").description("<code>APPLIED</code> 반영 · <code>OUTDATED</code> 늦게 와서 무시 · <code>UNKNOWN_ORDER</code> 모르는 주문"),
					fieldWithPath("data.histories[].occurredAt").type(JsonFieldType.STRING).optional()
						.description("웹훅의 사건 시각. 재확인이면 null"),
					fieldWithPath("data.histories[].recordedAt").description("서버가 이력을 남긴 시각"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("admin-059")
	@DisplayName("구독이 없는 사용자의 구독 조회는 빈 배열이다")
	void 구독이_없으면_빈_배열이다() throws Exception {
		when(adminSubscriptionService.find(USER_ID)).thenReturn(new AdminSubscriptionStatus(List.of(), List.of()));

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get(PATH, USER_ID)
			.header(ADMIN_KEY, PRESENTED_KEY));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subscriptions").isEmpty())
			.andExpect(jsonPath("$.data.histories").isEmpty());
	}
}
