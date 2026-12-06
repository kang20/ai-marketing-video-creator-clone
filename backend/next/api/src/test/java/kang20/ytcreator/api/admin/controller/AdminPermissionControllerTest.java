package kang20.ytcreator.api.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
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
import kang20.ytcreator.domain.admin.service.AdminPermissionService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AdminPermissionController.class)
class AdminPermissionControllerTest extends ControllerTest {

	private static final String PATH = "/api/v1/admin/accounts/{accountId}/permissions/{feature}";

	private static final Long OPERATOR_ID = 2L;

	private static final String FEATURE = "member.view";

	@MockitoBean
	private AdminPermissionService adminPermissionService;

	@BeforeEach
	void grantMaster() {
		when(adminAccessService.authenticate(any(), any(), any()))
			.thenReturn(AdminAccess.granted(new AdminAccount(1L, "kang", AdminGrade.MASTER)));
		when(adminAccessService.isPermitted(any(), any())).thenReturn(true);
	}

	@Test
	@Verification("admin-017")
	@DisplayName("OPERATOR 의 기능 권한을 켜면 204 다")
	void 기능_권한을_켠다() throws Exception {
		ResultActions result = change(FEATURE, "{\"enabled\":true,\"reason\":\"회원 문의 응대\"}");

		result.andExpect(status().isNoContent())
			.andDo(document("admin-permission-change",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(AdminAccountControllerTest.adminKeyHeader()),
				pathParameters(
					parameterWithName("accountId").description("대상 OPERATOR 계정 번호. MASTER 면 400 COMMON_001"),
					parameterWithName("feature").description("운영자 기능 키. MASTER 전용 기능 · 없는 기능이면 400 COMMON_001")),
				requestFields(
					fieldWithPath("enabled").description("true 면 켠다 · false 면 끈다. 그 OPERATOR 의 다음 요청부터 반영된다"),
					AdminAccountControllerTest.reasonField())));
		verify(adminPermissionService).change(OPERATOR_ID, FEATURE, true);
	}

	@Test
	@Verification("admin-018")
	@DisplayName("OPERATOR 의 기능 권한을 끄면 204 다")
	void 기능_권한을_끈다() throws Exception {
		ResultActions result = change(FEATURE, "{\"enabled\":false,\"reason\":\"응대 종료\"}");

		result.andExpect(status().isNoContent());
		verify(adminPermissionService).change(OPERATOR_ID, FEATURE, false);
	}

	@Test
	@Verification("admin-019")
	@DisplayName("MASTER 전용 기능을 켜려 하면 400 COMMON_001 이다")
	void MASTER_전용_기능은_400_이다() throws Exception {
		doThrow(new CoreException(ErrorType.INVALID_REQUEST))
			.when(adminPermissionService).change(OPERATOR_ID, "account.create", true);

		ResultActions result = change("account.create", "{\"enabled\":true,\"reason\":\"계정 관리 위임\"}");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"))
			.andDo(document("admin-permission-change-fail-not-grantable",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(AdminAccountControllerTest.errorFields(
					"COMMON_001 — 켤 수 없는 기능(MASTER 전용 · 없는 기능)이거나 대상이 OPERATOR 가 아니다"))));
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 기능 권한을 바꾸면 400 이고 바꾸지 않는다")
	void 사유_없는_권한_변경은_400_이다() throws Exception {
		ResultActions result = change(FEATURE, "{\"enabled\":true}");

		result.andExpect(status().isBadRequest());
		verifyNoInteractions(adminPermissionService);
	}

	private ResultActions change(String feature, String body) throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.put(PATH, OPERATOR_ID, feature)
			.header("X-Admin-Key", "ytca_presentedKey0000000000000000000000000000000")
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}
}
