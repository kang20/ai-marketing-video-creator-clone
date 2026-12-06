package kang20.ytcreator.api.payment.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.payment.model.GrantResult;
import kang20.ytcreator.domain.payment.service.PaymentService;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest extends ControllerTest {

	private static final String GRANT_PATH = "/api/v1/payments/grant";

	private static final Long USER_ID = 1L;

	private static final String ORDER_ID = "13c9a1ff-6f0e-4a2b-9f10-5c7a1e2d3b4c";

	private static final String BODY = "{ \"orderId\": \"" + ORDER_ID + "\" }";

	@MockitoBean
	private PaymentService paymentService;

	@Test
	@Verification("payment-001")
	@DisplayName("지급은 200 으로 무엇을 지급했는지 답한다 — 재요청도 같은 응답이다")
	void 지급은_무엇을_지급했는지_답한다() throws Exception {
		when(paymentService.grant(any(UserContext.class), eq(ORDER_ID)))
			.thenReturn(new GrantResult(true, ORDER_ID, ProductType.CREDIT));

		ResultActions result = grant(BODY);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data.granted").value(true))
			.andExpect(jsonPath("$.data.productType").value("CREDIT"))
			.andDo(document("payment-grant",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION)
					.description("Bearer access 토큰 — 이 토큰의 사용자가 그대로 주문의 소유자가 된다(선점)")),
				requestFields(fieldWithPath("orderId")
					.description("토스가 지급 콜백으로 넘겨준 주문 식별자. sku 는 보내지 않는다 — 무엇을 샀는지는"
						+ " 서버가 토스에 조회한 값으로만 판별한다")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.granted").description("지급됐으면 true. 재요청도 true 다(멱등)"),
					fieldWithPath("data.orderId").description("지급한 주문 식별자 — 요청한 orderId 그대로"),
					fieldWithPath("data.productType")
						.description("무엇을 지급했는지 — CREDIT(횟수권) · SUBSCRIPTION(기간권). 화면 분기용"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("payment-002")
	@DisplayName("지급 응답에는 지급한 주문 식별자가 담긴다")
	void 지급_응답에는_주문_식별자가_담긴다() throws Exception {
		when(paymentService.grant(any(UserContext.class), eq(ORDER_ID)))
			.thenReturn(new GrantResult(true, ORDER_ID, ProductType.CREDIT));

		ResultActions result = grant(BODY);

		result.andExpect(jsonPath("$.data.orderId").value(ORDER_ID));
	}

	@Test
	@Verification("payment-003")
	@DisplayName("지급 요청의 사용자는 access 토큰의 사용자다")
	void 지급_요청의_사용자는_토큰의_사용자다() throws Exception {
		when(paymentService.grant(eq(new UserContext(USER_ID)), eq(ORDER_ID)))
			.thenReturn(new GrantResult(true, ORDER_ID, ProductType.SUBSCRIPTION));

		ResultActions result = grant(BODY);

		result.andExpect(jsonPath("$.data.productType").value("SUBSCRIPTION"));
	}

	@Test
	@Verification("payment-015")
	@DisplayName("결제가 확정되지 않은 주문은 409 PAY_002 다 — 잠시 후 재시도")
	void 결제가_확정되지_않으면_PAY_002_다() throws Exception {
		grantThrows(ErrorType.PAYMENT_IN_PROGRESS);

		expectError(status().isConflict(), ErrorType.PAYMENT_IN_PROGRESS, "payment-grant-fail-in-progress",
			"PAY_002 — 주문이 아직 진행 중이다. 콜백에서 false 를 돌려 미결로 남기고 복원 흐름에 맡긴다");
	}

	@Test
	@Verification("payment-016")
	@DisplayName("결제 실패·환불된 주문은 409 PAY_003 이다 — 재시도 금지")
	void 결제_실패_환불은_PAY_003_이다() throws Exception {
		grantThrows(ErrorType.PAYMENT_NOT_COMPLETED);

		expectError(status().isConflict(), ErrorType.PAYMENT_NOT_COMPLETED, "payment-grant-fail-not-purchased",
			"PAY_003 — 결제가 완료되지 않았거나 환불된 주문이다. 다시 요청해도 결과가 같다");
	}

	@Test
	@Verification("payment-017")
	@DisplayName("우리 주문이 아니면 404 PAY_004 다")
	void 우리_주문이_아니면_PAY_004_다() throws Exception {
		grantThrows(ErrorType.ORDER_NOT_FOUND);

		expectError(status().isNotFound(), ErrorType.ORDER_NOT_FOUND, "payment-grant-fail-not-found",
			"PAY_004 — 주문을 찾을 수 없거나 우리 미니앱의 주문이 아니다(모르는 상품 코드 포함)");
	}

	@Test
	@Verification("payment-012")
	@DisplayName("남의 주문에 지급을 요청하면 409 PAY_005 다 — 소유자는 바뀌지 않는다")
	void 남의_주문은_PAY_005_다() throws Exception {
		grantThrows(ErrorType.ORDER_OWNED_BY_OTHER);

		expectError(status().isConflict(), ErrorType.ORDER_OWNED_BY_OTHER, "payment-grant-fail-owned-by-other",
			"PAY_005 — 다른 사용자에게 귀속된 주문이다. 복원 중이면 조용히 건너뛴다");
	}

	@Test
	@Verification("payment-020")
	@DisplayName("토스에 주문을 확인하지 못하면 502 PAY_006 이다 — 재시도 대상")
	void 토스_확인_실패는_PAY_006_이다() throws Exception {
		grantThrows(ErrorType.PAYMENT_UNVERIFIED);

		expectError(status().isBadGateway(), ErrorType.PAYMENT_UNVERIFIED, "payment-grant-fail-upstream",
			"PAY_006 — 토스에 주문 상태를 확인하지 못했다(장애·네트워크 오류·시간 초과). 같은 주문으로 나중에"
				+ " 다시 요청하면 성공할 수 있다");
	}

	@Test
	@Verification("payment-004")
	@DisplayName("orderId 가 비어 있으면 400 COMMON_001 이다")
	void 빈_orderId_는_COMMON_001_이다() throws Exception {
		ResultActions result = grant("{ \"orderId\": \"\" }");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
	}

	@Test
	@Verification("payment-004")
	@DisplayName("빈 주문 식별자는 만들 수 없다")
	void 공백뿐인_orderId_는_COMMON_001_이다() throws Exception {
		ResultActions result = grant("{ \"orderId\": \"   \" }");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
	}

	@Test
	@Verification("payment-004")
	@DisplayName("null 주문 식별자는 만들 수 없다")
	void orderId_가_없으면_COMMON_001_이다() throws Exception {
		ResultActions result = grant("{}");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
	}

	@Test
	@Verification("payment-004")
	@DisplayName("빈 주문 식별자로는 인자 자체를 만들 수 없다 — 토스는 부를 일이 없다")
	void 빈_orderId_는_지급을_부르지_않는다() throws Exception {
		grant("{ \"orderId\": \"\" }");

		verifyNoInteractions(paymentService);
	}

	@Test
	@Verification("payment-005")
	@DisplayName("access 토큰 없이 지급을 요청하면 401 AUTH_001 이다")
	void 토큰_없는_지급_요청은_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(post(GRANT_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content(BODY));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
	}

	private ResultActions grant(String body) throws Exception {
		return mockMvc.perform(post(GRANT_PATH)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private void grantThrows(ErrorType errorType) {
		when(paymentService.grant(any(UserContext.class), eq(ORDER_ID))).thenThrow(new CoreException(errorType));
	}

	private void expectError(ResultMatcher expectedStatus, ErrorType errorType, String snippet,
			String codeDescription) throws Exception {
		ResultActions result = grant(BODY);

		result.andExpect(expectedStatus)
			.andExpect(jsonPath("$.result").value("ERROR"))
			.andExpect(jsonPath("$.error.code").value(errorType.getCode()))
			.andExpect(jsonPath("$.error.message").value(errorType.getMessage()))
			.andDo(document(snippet,
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description(codeDescription),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}
}
