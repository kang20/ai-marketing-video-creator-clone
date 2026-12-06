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
import kang20.ytcreator.domain.admin.model.AdminOrder;
import kang20.ytcreator.domain.admin.service.AdminOrderService;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AdminOrderController.class)
class AdminOrderControllerTest extends ControllerTest {

	private static final Long USER_ID = 42L;

	@MockitoBean
	private AdminOrderService adminOrderService;

	@BeforeEach
	void grantOperator() {
		when(adminAccessService.authenticate(any(), any(), any()))
			.thenReturn(AdminAccess.granted(new AdminAccount(3L, "partner", AdminGrade.OPERATOR)));
		when(adminAccessService.isPermitted(any(), any())).thenReturn(true);
	}

	@Test
	@Verification("admin-050")
	@DisplayName("주문 목록을 조회하면 주문마다 주문 식별자 · 상품 코드 · 상품 유형 · 지급 시각을 돌려준다")
	void 주문_목록을_조회한다() throws Exception {
		when(adminOrderService.findAll(USER_ID)).thenReturn(List.of(
			new AdminOrder("8a7f3c2e-1b4d-4e5f-9a6b-7c8d9e0f1a2b", "subscription-monthly", ProductType.SUBSCRIPTION,
				LocalDateTime.of(2026, 11, 13, 9, 0)),
			new AdminOrder("13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0", "credit-1", ProductType.CREDIT,
				LocalDateTime.of(2026, 11, 12, 18, 0))));

		ResultActions result = mockMvc.perform(
			RestDocumentationRequestBuilders.get("/api/v1/admin/users/{userId}/orders", USER_ID)
				.header("X-Admin-Key", "ytca_presentedKey0000000000000000000000000000000"));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.orders.length()").value(2))
			.andExpect(jsonPath("$.data.orders[1].productType").value("CREDIT"))
			.andDo(document("admin-order-find",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(AdminAccountControllerTest.adminKeyHeader()),
				pathParameters(AdminCreditControllerTest.userIdParameter()),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.orders[]").description("지급한 주문 — 최근 것부터. 지급되지 않은 주문은 토스에만 있어 나오지 않는다"),
					fieldWithPath("data.orders[].orderId").description("주문 식별자"),
					fieldWithPath("data.orders[].sku").description("상품 코드"),
					fieldWithPath("data.orders[].productType").description("<code>CREDIT</code> · <code>SUBSCRIPTION</code>"),
					fieldWithPath("data.orders[].grantedAt").description("지급 시각"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}
}
