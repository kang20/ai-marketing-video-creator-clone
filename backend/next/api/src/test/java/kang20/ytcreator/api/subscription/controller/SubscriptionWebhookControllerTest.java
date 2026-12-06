package kang20.ytcreator.api.subscription.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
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

import java.time.LocalDateTime;
import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.domain.subscription.service.SubscriptionStatusService;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(SubscriptionController.class)
class SubscriptionWebhookControllerTest extends ControllerTest {

	private static final String WEBHOOK_PATH = "/api/v1/webhooks/toss/subscription";

	private static final String HEADER = "Basic eXRjcmVhdG9yOnRlc3Qtd2ViaG9vay1zZWNyZXQ=";

	private static final String ORDER_ID = "13c9a1ff-6f0e-4a2b-9f10-5c7a1e2d3b4c";

	private static final String STATUS_CHANGED_BODY = """
		{
		  "eventType": "subscription.status_changed",
		  "eventVersion": "1.0",
		  "occurredAt": "2026-05-06T00:00:00",
		  "orderId": "13c9a1ff-6f0e-4a2b-9f10-5c7a1e2d3b4c",
		  "sku": "premium.monthly",
		  "changeReason": "RENEWED",
		  "subscription": {
		    "previous": { "status": "ACTIVE", "accessGranted": true, "expiresAt": "2026-05-06T00:00:00", "autoRenew": true },
		    "current":  { "status": "ACTIVE", "accessGranted": true, "expiresAt": "2026-06-06T00:00:00", "autoRenew": true }
		  }
		}
		""";

	private static final String REGISTRATION_BODY = """
		{
		  "eventType": "callback.registration_verification",
		  "occurredAt": "2026-05-06T00:00:00"
		}
		""";

	@MockitoBean
	private SubscriptionStatusService subscriptionStatusService;

	@BeforeEach
	void acceptOnlyRegisteredSecret() {
		doAnswer(invocation -> {
			if (!HEADER.equals(invocation.getArgument(0))) {
				throw new CoreException(ErrorType.INVALID_TOKEN);
			}
			return null;
		}).when(subscriptionStatusService).handleWebhook(any(), any(SubscriptionWebhook.class));
	}

	@Test
	@Verification("subscription-007")
	@DisplayName("S12 — 시크릿이 맞으면 204 로 수신한다 — 본문 없음")
	void 시크릿이_맞으면_204_다() throws Exception {
		ResultActions result = receive(HEADER, STATUS_CHANGED_BODY);

		result.andExpect(status().isNoContent())
			.andExpect(content().string(""))
			.andDo(document("subscription-webhook",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION)
					.description("<code>Basic {콘솔에 등록한 Basic Auth 헤더 값}</code>. 진위를 확인하는 유일한 수단이다"
						+ " — 서명은 없다. 스킴이 다르거나 값이 다르거나 없으면 401")),
				requestFields(
					fieldWithPath("eventType").description("<code>subscription.status_changed</code> 또는"
						+ " <code>callback.registration_verification</code>"),
					fieldWithPath("eventVersion").description("고정 <code>1.0</code>"),
					fieldWithPath("occurredAt").description("발생 시각(시간대 없는 ISO-8601). 반영 순서를 정한다"
						+ " — 이미 반영한 웹훅보다 같거나 이르면 반영하지 않는다. 비어 올 수 있다"),
					fieldWithPath("orderId").description("구독을 찾는 키. 모르는 주문이면 아무것도 하지 않는다"),
					fieldWithPath("sku").description("상품 코드. 쓰지 않는다"),
					fieldWithPath("changeReason").description("변경 사유. 분기하지 않는다"),
					fieldWithPath("subscription.previous").optional()
						.description("변경 전 상태. 생략될 수 있다. 우리 상태와 다르면 웹훅 유실로 기록한다"),
					fieldWithPath("subscription.previous.status").optional().description("변경 전 구독 상태"),
					fieldWithPath("subscription.previous.accessGranted").optional().description("쓰지 않는다"),
					fieldWithPath("subscription.previous.expiresAt").optional().description("변경 전 만료 시각"),
					fieldWithPath("subscription.previous.autoRenew").optional().description("변경 전 자동 갱신 여부"),
					fieldWithPath("subscription.current").description("변경 후 상태 — 반영하는 값이다"),
					fieldWithPath("subscription.current.status")
						.description("ACTIVE · IN_GRACE_PERIOD · ON_HOLD · PAUSED · EXPIRED · REVOKED. 모르는 값은 400"),
					fieldWithPath("subscription.current.accessGranted").description("쓰지 않는다"),
					fieldWithPath("subscription.current.expiresAt").optional()
						.description("만료 시각. 비면 기존 값을 유지한다"),
					fieldWithPath("subscription.current.autoRenew").optional()
						.description("자동 갱신 여부. 비면 기존 값을 유지한다"))));
	}

	@Test
	@DisplayName("웹훅 본문의 주문 식별자 · 발생 시각 · 변경 전후 상태를 그대로 넘긴다")
	void 웹훅_본문을_그대로_넘긴다() throws Exception {
		receive(HEADER, STATUS_CHANGED_BODY);

		ArgumentCaptor<SubscriptionWebhook> captured = ArgumentCaptor.forClass(SubscriptionWebhook.class);
		verify(subscriptionStatusService).handleWebhook(eq(HEADER), captured.capture());
		assertThat(captured.getValue()).isEqualTo(new SubscriptionWebhook("subscription.status_changed",
			LocalDateTime.of(2026, 5, 6, 0, 0), ORDER_ID, "RENEWED",
			new SubscriptionWebhook.Snapshot("ACTIVE", LocalDateTime.of(2026, 5, 6, 0, 0), true),
			new SubscriptionWebhook.Snapshot("ACTIVE", LocalDateTime.of(2026, 6, 6, 0, 0), true)));
	}

	@Test
	@Verification("subscription-011")
	@DisplayName("S12 — 콜백 URL 등록 검증 이벤트도 204 로 수신한다")
	void 등록_검증_이벤트도_204_다() throws Exception {
		ResultActions result = receive(HEADER, REGISTRATION_BODY);

		result.andExpect(status().isNoContent())
			.andDo(document("subscription-webhook-registration",
				requestPreprocessor(), responsePreprocessor(),
				requestFields(
					fieldWithPath("eventType").description("<code>callback.registration_verification</code>"),
					fieldWithPath("occurredAt").description("발생 시각"))));
	}

	@Test
	@DisplayName("상태 변경 내용이 통째로 빠진 웹훅은 변경 전후 상태 없이 넘긴다")
	void 상태_변경_내용이_없으면_비워서_넘긴다() throws Exception {
		receive(HEADER, REGISTRATION_BODY);

		ArgumentCaptor<SubscriptionWebhook> captured = ArgumentCaptor.forClass(SubscriptionWebhook.class);
		verify(subscriptionStatusService).handleWebhook(eq(HEADER), captured.capture());
		assertThat(captured.getValue().current()).isNull();
	}

	@Test
	@Verification("subscription-008")
	@DisplayName("S12 — 시크릿이 다르면 401 AUTH_002 로 거부한다")
	void 시크릿이_다르면_401_이다() throws Exception {
		ResultActions result = receive("Basic Zm9yZ2VkOmZvcmdlZA==", STATUS_CHANGED_BODY);

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value(ErrorType.INVALID_TOKEN.getCode()))
			.andDo(document("subscription-webhook-fail-forged",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_002 — Basic Auth 값이 다르다. 아무것도 반영하지 않는다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@Verification("subscription-008")
	@DisplayName("S12 — Authorization 헤더가 없으면 400 이 아니라 401 AUTH_002 다")
	void 헤더가_없으면_401_이다() throws Exception {
		ResultActions result = mockMvc.perform(post(WEBHOOK_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content(STATUS_CHANGED_BODY));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value(ErrorType.INVALID_TOKEN.getCode()));
	}

	@Test
	@DisplayName("웹훅은 access 토큰 없이 받는다")
	void 웹훅은_토큰_없이_받는다() throws Exception {
		ResultActions result = receive(HEADER, STATUS_CHANGED_BODY);

		result.andExpect(status().isNoContent());
	}

	private ResultActions receive(String authorization, String body) throws Exception {
		return mockMvc.perform(post(WEBHOOK_PATH)
			.header(HttpHeaders.AUTHORIZATION, authorization)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}
}
