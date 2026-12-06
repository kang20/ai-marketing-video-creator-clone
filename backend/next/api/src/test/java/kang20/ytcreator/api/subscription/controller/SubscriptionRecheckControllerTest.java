package kang20.ytcreator.api.subscription.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.subscription.model.SubscriptionRecheck;
import kang20.ytcreator.domain.subscription.service.SubscriptionStatusService;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(SubscriptionController.class)
class SubscriptionRecheckControllerTest extends ControllerTest {

	private static final String RECHECK_PATH = "/api/v1/subscriptions/recheck";

	private static final Long USER_ID = 1L;

	private static final String BODY = """
		{
		  "orderId": "sub-order-1",
		  "status": "ACTIVE",
		  "expiresAt": "2026-09-06T00:00:00",
		  "autoRenew": true
		}
		""";

	@MockitoBean
	private SubscriptionStatusService subscriptionStatusService;

	@Test
	@Verification("subscription-037")
	@DisplayName("S16 — 재확인은 204 로 답한다 — 본문 없음. 보정할 것이 없어도 204 다")
	void 재확인은_204_다() throws Exception {
		ResultActions result = recheck(BODY);

		result.andExpect(status().isNoContent())
			.andExpect(content().string(""))
			.andDo(document("subscription-recheck",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION)
					.description("Bearer access 토큰 — 이 토큰의 사용자 구독만 보정한다")),
				requestFields(
					fieldWithPath("orderId").description("보정할 구독의 주문 식별자. SDK <code>getSubscriptionInfo</code>"
						+ " 를 부를 때 넘긴 값이다. 이용권 거부(PAY_007) 응답의 <code>error.data.orderId</code> 로도 받는다."
						+ " 모르는 주문 · 남의 주문이어도 204"),
					fieldWithPath("status").description("SDK 가 준 구독 상태. 모르는 값은 400 COMMON_001"),
					fieldWithPath("expiresAt").optional().description("만료 시각(시간대 없는 ISO-8601). 비면 기존 값을 유지한다"),
					fieldWithPath("autoRenew").description("자동 갱신 여부. 필수"))));
	}

	@Test
	@DisplayName("재확인의 사용자는 access 토큰의 사용자다")
	void 재확인의_사용자는_토큰의_사용자다() throws Exception {
		recheck(BODY);

		verify(subscriptionStatusService).recheck(eq(new UserContext(USER_ID)), any(SubscriptionRecheck.class));
	}

	@Test
	@Verification("subscription-046")
	@DisplayName("S16 — 모르는 상태 값이면 400 COMMON_001 이다")
	void 모르는_상태_값은_400_이다() throws Exception {
		doThrow(new CoreException(ErrorType.INVALID_REQUEST))
			.when(subscriptionStatusService).recheck(any(UserContext.class), any(SubscriptionRecheck.class));

		ResultActions result = recheck("""
			{ "orderId": "sub-order-1", "status": "SOMETHING_ELSE", "expiresAt": null, "autoRenew": true }
			""");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"))
			.andDo(document("subscription-recheck-fail-unknown-status",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("COMMON_001 — 구독 상태 여섯에 없는 값이다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@Verification("subscription-045")
	@DisplayName("S16 — orderId·status 가 비었거나 autoRenew 가 없으면 400 COMMON_001 이다")
	void 상태가_비면_400_이다() throws Exception {
		ResultActions result = recheck("""
			{ "orderId": "sub-order-1", "status": "", "expiresAt": "2026-09-06T00:00:00", "autoRenew": true }
			""");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
	}

	@Test
	@Verification("subscription-045")
	@DisplayName("자동 갱신 여부가 없는 재확인은 400 COMMON_001 이다")
	void 자동_갱신_여부가_없으면_400_이다() throws Exception {
		ResultActions result = recheck("""
			{ "orderId": "sub-order-1", "status": "ACTIVE", "expiresAt": "2026-09-06T00:00:00" }
			""");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
	}

	@Test
	@Verification("subscription-045")
	@DisplayName("주문 식별자가 없는 재확인은 400 COMMON_001 이다")
	void 주문_식별자가_없으면_400_이다() throws Exception {
		ResultActions result = recheck("""
			{ "status": "ACTIVE", "expiresAt": "2026-09-06T00:00:00", "autoRenew": true }
			""");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
	}

	@Test
	@Verification("subscription-045")
	@DisplayName("형식이 틀린 재확인은 보정을 부르지 않는다")
	void 형식이_틀리면_보정을_부르지_않는다() throws Exception {
		recheck("""
			{ "status": "ACTIVE", "expiresAt": "2026-09-06T00:00:00", "autoRenew": true }
			""");

		verifyNoInteractions(subscriptionStatusService);
	}

	@Test
	@Verification("subscription-039")
	@DisplayName("S16 — expiresAt 이 null 이어도 204 다 — 비면 서버가 아는 만료를 유지한다")
	void 만료가_비어도_204_다() throws Exception {
		ResultActions result = recheck("""
			{ "orderId": "sub-order-1", "status": "IN_GRACE_PERIOD", "expiresAt": null, "autoRenew": false }
			""");

		result.andExpect(status().isNoContent());
		verify(subscriptionStatusService).recheck(any(UserContext.class),
			eq(new SubscriptionRecheck("sub-order-1", "IN_GRACE_PERIOD", null, false)));
	}

	@Test
	@DisplayName("access 토큰 없이 재확인하면 401 AUTH_001 이다")
	void 토큰_없는_재확인은_401_이다() throws Exception {
		ResultActions result = mockMvc.perform(post(RECHECK_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content(BODY));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
	}

	private ResultActions recheck(String body) throws Exception {
		return mockMvc.perform(post(RECHECK_PATH)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}
}
