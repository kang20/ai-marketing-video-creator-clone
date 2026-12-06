package kang20.ytcreator.api.mypage.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.Map;
import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.auth.model.MyInfo;
import kang20.ytcreator.domain.auth.service.MyInfoService;
import kang20.ytcreator.domain.entitlement.model.EntitlementStatus;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.domain.entitlement.service.EntitlementQueryService;
import kang20.ytcreator.domain.job.service.JobService;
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

@WebMvcTest(MypageController.class)
class MypageControllerTest extends ControllerTest {

	private static final String PATH = "/api/v1/mypage";

	private static final Long USER_ID = 1L;

	private static final UserContext USER = new UserContext(USER_ID);

	private static final MyInfo MY_INFO = new MyInfo("빠른다람쥐4821", LocalDateTime.of(2026, 8, 11, 10, 30, 0));

	private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 7, 0, 0);

	@MockitoBean
	private MyInfoService myInfoService;

	@MockitoBean
	private JobService jobService;

	@MockitoBean
	private EntitlementQueryService entitlementQueryService;

	@Test
	@Verification("mypage-001")
	@DisplayName("마이페이지 조회는 200 으로 닉네임 · 처음 등록된 시각 · 작업 수 · 횟수권 잔고 · 기간권 상태를 답한다")
	void 마이페이지_조회는_200_이다() throws Exception {
		given(4L, new EntitlementStatus(3L, SubscriptionAccess.alive(), EXPIRES_AT));

		ResultActions result = find();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nickname").value("빠른다람쥐4821"))
			.andExpect(jsonPath("$.data.registeredAt").value("2026-08-11T10:30:00"))
			.andExpect(jsonPath("$.data.jobCount").value(4))
			.andExpect(jsonPath("$.data.credits").value(3))
			.andExpect(jsonPath("$.data.subscription.standing").value("ALIVE"))
			.andDo(document("mypage-find",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.nickname").description("닉네임 — 내 정보 조회(GET /api/v1/users/me)와 같은 값"),
					fieldWithPath("data.registeredAt").description("처음 등록된 시각(KST, ISO-8601) — 내 정보 조회와 같은 값"),
					fieldWithPath("data.jobCount").description("내가 연 작업 전체의 개수 — 상태 · 상품을 가리지 않는다. 없으면 0"),
					fieldWithPath("data.credits").description("횟수권 잔고 — 이용권 조회(GET /api/v1/entitlements)와 같은 값"),
					fieldWithPath("data.subscription.standing")
						.description("기간권 상태 — ALIVE(살아 있음) · STALE(상태 미확인, 재확인 필요) · NONE(없음)"),
					fieldWithPath("data.subscription.expiresAt").type(JsonFieldType.STRING).optional()
						.description("기간권 만료 시각(KST, ISO-8601) — ALIVE · STALE 일 때만, NONE 이면 null"),
					fieldWithPath("data.subscription.orderId").type(JsonFieldType.STRING).optional()
						.description("재확인(POST /api/v1/subscriptions/recheck)에 쓸 주문 식별자 — STALE 일 때만, 그 밖에는 null"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("mypage-004")
	@DisplayName("기간권이 살아 있으면 만료 시각을 담고 주문 식별자는 없다")
	void 살아_있으면_만료_시각을_담는다() throws Exception {
		given(0L, new EntitlementStatus(0L, SubscriptionAccess.alive(), EXPIRES_AT));

		ResultActions result = find();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subscription.expiresAt").value("2026-12-07T00:00:00"))
			.andExpect(jsonPath("$.data.subscription.orderId").isEmpty());
	}

	@Test
	@Verification("mypage-004")
	@DisplayName("기간권이 상태 미확인이면 만료 시각과 재확인에 쓸 주문 식별자를 담는다")
	void 상태_미확인이면_만료_시각과_주문_식별자를_담는다() throws Exception {
		given(0L, new EntitlementStatus(0L, SubscriptionAccess.stale("sub-order-1"), EXPIRES_AT));

		ResultActions result = find();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subscription.standing").value("STALE"))
			.andExpect(jsonPath("$.data.subscription.expiresAt").value("2026-12-07T00:00:00"))
			.andExpect(jsonPath("$.data.subscription.orderId").value("sub-order-1"));
	}

	@Test
	@Verification("mypage-005")
	@DisplayName("마이페이지 응답에는 사용자 식별자 · 익명키가 없다")
	void 응답에는_식별자와_익명키가_없다() throws Exception {
		given(0L, new EntitlementStatus(0L, SubscriptionAccess.none(), null));

		String body = find().andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

		Map<String, Object> data = JsonPath.read(body, "$.data");
		assertThat(data).containsOnlyKeys("nickname", "registeredAt", "jobCount", "credits", "subscription");
		assertThat(JsonPath.<Map<String, Object>>read(body, "$.data.subscription"))
			.containsOnlyKeys("standing", "expiresAt", "orderId");
	}

	@Test
	@Verification("mypage-007")
	@DisplayName("토큰 없이 마이페이지를 조회하면 401 AUTH_001 이다")
	void 토큰이_없으면_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get(PATH));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"))
			.andDo(document("mypage-find-fail-unauthorized",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_001 — 토큰 없음"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).optional().description("부가 정보 — 이 오류는 없다"))));
		verifyNoInteractions(myInfoService, jobService, entitlementQueryService);
	}

	@Test
	@Verification("mypage-008")
	@DisplayName("담을 값 중 하나를 읽지 못하면 일부 값 없이 500 COMMON_002 로 답한다")
	void 값_하나를_읽지_못하면_오류로_답한다() throws Exception {
		when(myInfoService.find(eq(USER))).thenReturn(MY_INFO);
		when(jobService.count(eq(USER))).thenThrow(new IllegalStateException("job count unavailable"));
		when(entitlementQueryService.find(eq(USER)))
			.thenReturn(new EntitlementStatus(3L, SubscriptionAccess.none(), null));

		ResultActions result = find();

		result.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.result").value("ERROR"))
			.andExpect(jsonPath("$.error.code").value("COMMON_002"))
			.andExpect(jsonPath("$.data").isEmpty());
	}

	private void given(long jobCount, EntitlementStatus status) {
		when(myInfoService.find(eq(USER))).thenReturn(MY_INFO);
		when(jobService.count(eq(USER))).thenReturn(jobCount);
		when(entitlementQueryService.find(eq(USER))).thenReturn(status);
	}

	private ResultActions find() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.get(PATH)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
	}
}
