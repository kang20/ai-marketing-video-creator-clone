package kang20.ytcreator.api.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.restdocs.request.RequestDocumentation.queryParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminUser;
import kang20.ytcreator.domain.admin.model.AdminUserSearch;
import kang20.ytcreator.domain.admin.service.AdminUserService;
import kang20.ytcreator.model.admin.AdminGrade;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AdminUserController.class)
class AdminUserControllerTest extends ControllerTest {

	private static final String ADMIN_KEY = "X-Admin-Key";

	private static final String PRESENTED_KEY = "ytca_presentedKey0000000000000000000000000000000";

	private static final Long USER_ID = 42L;

	private static final String NICKNAME = "용감한고양이";

	private static final AdminUser USER = new AdminUser(USER_ID, NICKNAME,
		LocalDateTime.of(2026, 11, 1, 10, 0), LocalDateTime.of(2026, 11, 13, 9, 30));

	@MockitoBean
	private AdminUserService adminUserService;

	@BeforeEach
	void grantMaster() {
		when(adminAccessService.authenticate(any(), any(), any()))
			.thenReturn(AdminAccess.granted(new AdminAccount(1L, "kang", AdminGrade.MASTER)));
		when(adminAccessService.isPermitted(any(), any())).thenReturn(true);
	}

	@Test
	@Verification("admin-036")
	@DisplayName("닉네임으로 사용자를 찾으면 사용자 식별자 · 닉네임 · 가입 시각 · 최근 접속 시각을 돌려준다")
	void 닉네임으로_사용자를_찾는다() throws Exception {
		when(adminUserService.find(new AdminUserSearch(null, NICKNAME))).thenReturn(USER);

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/admin/users")
			.header(ADMIN_KEY, PRESENTED_KEY).queryParam("nickname", NICKNAME));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.userId").value(USER_ID))
			.andExpect(jsonPath("$.data.nickname").value(NICKNAME))
			.andDo(document("admin-user-find",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(AdminAccountControllerTest.adminKeyHeader()),
				queryParameters(
					parameterWithName("userId").optional().description("사용자 식별자. <code>nickname</code> 과 둘 중 하나만 준다"),
					parameterWithName("nickname").optional().description("닉네임. <code>userId</code> 와 둘 중 하나만 준다")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.userId").description("사용자 식별자"),
					fieldWithPath("data.nickname").description("닉네임"),
					fieldWithPath("data.registeredAt").description("가입 시각"),
					fieldWithPath("data.lastAccessedAt").type(JsonFieldType.STRING).optional()
						.description("최근 접속 시각 — 마지막으로 refresh 토큰을 발급한 시각. 발급한 적이 없으면 null"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("admin-037")
	@DisplayName("사용자 식별자로 사용자를 찾으면 그 사용자를 돌려준다")
	void 사용자_식별자로_사용자를_찾는다() throws Exception {
		when(adminUserService.find(new AdminUserSearch(USER_ID, null))).thenReturn(USER);

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/admin/users")
			.header(ADMIN_KEY, PRESENTED_KEY).queryParam("userId", String.valueOf(USER_ID)));

		result.andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value(USER_ID));
	}

	@Test
	@Verification("admin-060")
	@DisplayName("사용자 찾기 응답에 익명키가 없다")
	void 사용자_찾기_응답에_익명키가_없다() throws Exception {
		when(adminUserService.find(new AdminUserSearch(USER_ID, null))).thenReturn(USER);

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/admin/users")
			.header(ADMIN_KEY, PRESENTED_KEY).queryParam("userId", String.valueOf(USER_ID)));

		result.andExpect(jsonPath("$.data.anonymousKey").doesNotExist());
	}

	@Test
	@Verification("admin-040")
	@DisplayName("없는 사용자를 찾으면 404 ADMIN_003 이다")
	void 없는_사용자는_404_다() throws Exception {
		when(adminUserService.find(any())).thenThrow(new CoreException(ErrorType.ADMIN_USER_NOT_FOUND));

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/admin/users")
			.header(ADMIN_KEY, PRESENTED_KEY).queryParam("nickname", "없는닉네임"));

		result.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("ADMIN_003"))
			.andDo(document("admin-user-fail-not-found",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(AdminAccountControllerTest.errorFields("ADMIN_003 — 그 식별자 · 닉네임의 사용자가 없다"))));
	}

	@Test
	@DisplayName("강제 재로그인하면 204 다")
	void 강제_재로그인한다() throws Exception {
		ResultActions result = mockMvc.perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/users/{userId}/force-relogin", USER_ID)
				.header(ADMIN_KEY, PRESENTED_KEY)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"기기 분실 신고\"}"));

		result.andExpect(status().isNoContent())
			.andDo(document("admin-user-force-relogin",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(AdminAccountControllerTest.adminKeyHeader()),
				pathParameters(parameterWithName("userId").description("대상 사용자 식별자")),
				requestFields(AdminAccountControllerTest.reasonField())));
		verify(adminUserService).forceRelogin(USER_ID);
	}

	@Test
	@DisplayName("없는 사용자를 강제 재로그인하면 404 ADMIN_003 이다")
	void 없는_사용자의_강제_재로그인은_404_다() throws Exception {
		doThrow(new CoreException(ErrorType.ADMIN_USER_NOT_FOUND)).when(adminUserService).forceRelogin(USER_ID);

		ResultActions result = mockMvc.perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/users/{userId}/force-relogin", USER_ID)
				.header(ADMIN_KEY, PRESENTED_KEY)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"기기 분실 신고\"}"));

		result.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("ADMIN_003"));
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 강제 재로그인하면 400 이고 폐기하지 않는다")
	void 사유_없는_강제_재로그인은_400_이다() throws Exception {
		ResultActions result = mockMvc.perform(
			RestDocumentationRequestBuilders.post("/api/v1/admin/users/{userId}/force-relogin", USER_ID)
				.header(ADMIN_KEY, PRESENTED_KEY)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"));

		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(adminUserService);
	}
}
