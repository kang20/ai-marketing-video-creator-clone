package kang20.ytcreator.api.entitlement.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.entitlement.model.EntitlementStatus;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.domain.entitlement.service.EntitlementQueryService;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(EntitlementController.class)
class EntitlementControllerTest extends ControllerTest {

	private static final Long USER_ID = 1L;

	private static final UserContext USER = new UserContext(USER_ID);

	@MockitoBean
	private EntitlementQueryService entitlementQueryService;

	@Test
	@Verification("entitlement-037")
	@DisplayName("이용권 조회는 200 으로 작업을 열 수 있는지 · 횟수권 잔고 · 기간권 상태를 답한다")
	void 이용권_조회는_200_이다() throws Exception {
		when(entitlementQueryService.find(eq(USER))).thenReturn(new EntitlementStatus(
			0L, SubscriptionAccess.alive(), LocalDateTime.of(2026, 12, 7, 0, 0)));

		ResultActions result = find();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.usable").value(true))
			.andExpect(jsonPath("$.data.credits").value(0))
			.andExpect(jsonPath("$.data.subscription.standing").value("ALIVE"))
			.andExpect(jsonPath("$.data.subscription.expiresAt").value("2026-12-07T00:00:00"))
			.andDo(document("entitlement-find",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.usable").description("지금 작업을 열 수 있는지 — 작업 열기와 같은 판정."
						+ " 기간권이 살아 있거나, 상태 미확인이 아니고 횟수권이 1 이상이면 true"),
					fieldWithPath("data.credits").description("횟수권 잔고"),
					fieldWithPath("data.subscription.standing")
						.description("기간권 상태 — ALIVE(살아 있음) · STALE(상태 미확인, 재확인 필요) · NONE(없음)"),
					fieldWithPath("data.subscription.expiresAt").type(JsonFieldType.STRING).optional()
						.description("기간권 만료 시각(KST, ISO-8601) — ALIVE · STALE 일 때만, NONE 이면 null"),
					fieldWithPath("data.subscription.orderId").type(JsonFieldType.STRING).optional()
						.description("재확인(POST /api/v1/subscriptions/recheck)에 쓸 주문 식별자 — STALE 일 때만, 그 밖에는 null"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("entitlement-039")
	@DisplayName("기간권이 상태 미확인이면 열 수 없고 재확인에 쓸 주문 식별자를 담는다")
	void 상태_미확인이면_주문_식별자를_담는다() throws Exception {
		when(entitlementQueryService.find(eq(USER))).thenReturn(new EntitlementStatus(
			3L, SubscriptionAccess.stale("sub-order-1"), LocalDateTime.of(2026, 11, 1, 0, 0)));

		ResultActions result = find();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.usable").value(false))
			.andExpect(jsonPath("$.data.subscription.standing").value("STALE"))
			.andExpect(jsonPath("$.data.subscription.orderId").value("sub-order-1"));
	}

	@Test
	@DisplayName("토큰 없이 이용권을 조회하면 401 이다")
	void 토큰이_없으면_401_이다() throws Exception {
		mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/entitlements"))
			.andExpect(status().isUnauthorized());
	}

	private ResultActions find() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/entitlements")
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
	}
}
