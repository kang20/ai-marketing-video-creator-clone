package kang20.ytcreator.api.tts.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.tts.model.BurnSubtitle;
import kang20.ytcreator.domain.tts.model.TtsOpened;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.domain.tts.service.TtsService;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

@WebMvcTest(TtsController.class)
class TtsControllerTest extends ControllerTest {

	private static final Long USER_ID = 1L;

	private static final Long JOB_ID = 9L;

	private static final String UPLOAD_URL = "https://storage.example.com/jobs/9/source?signature=…";

	@MockitoBean
	private TtsService ttsService;

	@Test
	@Verification("tts-019")
	@DisplayName("목소리 작업 열기는 200 으로 작업 번호와 원본 업로드 링크를 답한다")
	void 열기는_작업_번호와_업로드_링크를_답한다() throws Exception {
		when(ttsService.open(any(UserContext.class))).thenReturn(new TtsOpened(JOB_ID, UPLOAD_URL));

		ResultActions result = open();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data.jobId").value(JOB_ID))
			.andExpect(jsonPath("$.data.uploadUrl").value(UPLOAD_URL))
			.andDo(document("tts-open",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION)
					.description("Bearer access 토큰 — 이 토큰의 사용자가 작업의 소유자가 된다")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.jobId").description("작업 번호 — 이후 모든 요청의 경로 변수"),
					fieldWithPath("data.uploadUrl").description("원본 업로드용 단명 링크(15분). 대본 편집 링크는 작업 조회"
						+ " `GET /api/v1/jobs/{jobId}` 의 `links` 로 받는다"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@DisplayName("목소리 작업 열기의 사용자는 access 토큰의 사용자다")
	void 열기의_사용자는_토큰의_사용자다() throws Exception {
		when(ttsService.open(eq(new UserContext(USER_ID)))).thenReturn(new TtsOpened(JOB_ID, UPLOAD_URL));

		ResultActions result = open();

		result.andExpect(jsonPath("$.data.jobId").value(JOB_ID));
	}

	@Test
	@DisplayName("이용권이 없으면 목소리 작업 열기는 403 PAY_001 이다")
	void 이용권이_없으면_PAY_001_이다() throws Exception {
		when(ttsService.open(any(UserContext.class))).thenThrow(new CoreException(ErrorType.ENTITLEMENT_UNAVAILABLE));

		ResultActions result = open();

		expectError(result, status().isForbidden(), ErrorType.ENTITLEMENT_UNAVAILABLE, "tts-open-fail-no-pass",
			"PAY_001 — 이용 가능한 이용권이 없다. 결제 화면으로 유도한다. 작업은 만들어지지 않았다");
	}

	@Test
	@Verification("tts-024")
	@DisplayName("access 토큰 없이 목소리 작업을 열면 401 AUTH_001 이고 작업을 만들지 않는다")
	void 토큰_없는_열기는_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/voices"));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
		verifyNoInteractions(ttsService);
	}

	@Test
	@Verification({"tts-020", "tts-029"})
	@DisplayName("확정은 자막 굽기 선택을 받아 워커를 기다리지 않고 200 으로 바뀐 상태를 답한다")
	void 확정은_바뀐_상태를_답한다() throws Exception {
		when(ttsService.confirm(any(UserContext.class), eq(JOB_ID), eq(BurnSubtitle.of(true))))
			.thenReturn(TtsState.COMPLETED_SCRIPT);

		ResultActions result = confirm("{\"burnSubtitle\":true}");

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("COMPLETED_SCRIPT"))
			.andDo(document("tts-confirm",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				pathParameters(parameterWithName("jobId").description("열기 응답의 작업 번호")),
				requestFields(fieldWithPath("burnSubtitle").type(JsonFieldType.BOOLEAN).optional()
					.description("자막을 완성 영상에 구울지. 빼거나 본문 없이 보내면 굽는다(true). 확정 때 한 번 정하고 바꿀 수 없다")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.state").description("바뀐 작업 상태 — COMPLETED_SCRIPT(목소리 영상 제작을 워커에게 맡겼다)."
						+ " 생성 상태가 아닌 작업이면 현재 상태 그대로. 이후 진행은 작업 조회(폴링)로 본다"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("tts-030")
	@DisplayName("자막 굽기를 끄고 확정하면 끈 선택을 서비스에 넘긴다")
	void 자막_굽기를_끄면_끈_선택을_넘긴다() throws Exception {
		when(ttsService.confirm(any(UserContext.class), eq(JOB_ID), any(BurnSubtitle.class)))
			.thenReturn(TtsState.COMPLETED_SCRIPT);

		confirm("{\"burnSubtitle\":false}");

		verify(ttsService).confirm(new UserContext(USER_ID), JOB_ID, BurnSubtitle.of(false));
	}

	@Test
	@Verification("tts-031")
	@DisplayName("자막 굽기 선택이 빠진 확정은 굽는 선택으로 넘긴다")
	void 선택이_빠지면_굽는_선택으로_넘긴다() throws Exception {
		when(ttsService.confirm(any(UserContext.class), eq(JOB_ID), any(BurnSubtitle.class)))
			.thenReturn(TtsState.COMPLETED_SCRIPT);

		confirm("{}");

		verify(ttsService).confirm(new UserContext(USER_ID), JOB_ID, BurnSubtitle.of(true));
	}

	@Test
	@Verification("tts-031")
	@DisplayName("본문 없는 확정은 굽는 선택으로 넘긴다")
	void 본문이_없으면_굽는_선택으로_넘긴다() throws Exception {
		when(ttsService.confirm(any(UserContext.class), eq(JOB_ID), any(BurnSubtitle.class)))
			.thenReturn(TtsState.COMPLETED_SCRIPT);

		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/voices/{jobId}/confirm", JOB_ID)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));

		result.andExpect(status().isOk());
		verify(ttsService).confirm(new UserContext(USER_ID), JOB_ID, BurnSubtitle.of(true));
	}

	@Test
	@Verification("tts-010")
	@DisplayName("원본이나 대본이 저장소에 없으면 확정은 409 JOB_002 다")
	void 원본이나_대본이_없으면_JOB_002_다() throws Exception {
		when(ttsService.confirm(any(UserContext.class), eq(JOB_ID), any(BurnSubtitle.class)))
			.thenThrow(new CoreException(ErrorType.JOB_STATE_MISMATCH));

		ResultActions result = confirm("{\"burnSubtitle\":true}");

		expectError(result, status().isConflict(), ErrorType.JOB_STATE_MISMATCH, "tts-confirm-fail-not-uploaded",
			"JOB_002 — 원본이나 대본이 저장소에 없다. 둘 다 올린 뒤 다시 확정한다");
	}

	@Test
	@DisplayName("없는 작업·남의 작업의 확정은 404 SUBTITLE_001 이다")
	void 없는_작업의_확정은_SUBTITLE_001_이다() throws Exception {
		when(ttsService.confirm(any(UserContext.class), eq(JOB_ID), any(BurnSubtitle.class)))
			.thenThrow(new CoreException(ErrorType.JOB_NOT_FOUND));

		ResultActions result = confirm("{\"burnSubtitle\":true}");

		expectError(result, status().isNotFound(), ErrorType.JOB_NOT_FOUND, "tts-confirm-fail-not-found",
			"SUBTITLE_001 — 작업을 찾을 수 없다. 남의 작업도 같은 답이다(존재 비노출)");
	}

	@Test
	@DisplayName("자막 굽기 선택이 참 · 거짓이 아니면 400 COMMON_001 이다")
	void 선택이_참거짓이_아니면_COMMON_001_이다() throws Exception {
		ResultActions result = confirm("{\"burnSubtitle\":\"maybe\"}");

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(ttsService);
	}

	@Test
	@DisplayName("토큰 없는 확정은 401 AUTH_001 로 끝나고 컨트롤러까지 오지 않는다")
	void 토큰_없는_확정은_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/voices/{jobId}/confirm", JOB_ID)
			.contentType(MediaType.APPLICATION_JSON).content("{\"burnSubtitle\":true}"));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
		verifyNoInteractions(ttsService);
	}

	private ResultActions open() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/voices")
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
	}

	private ResultActions confirm(String body) throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/voices/{jobId}/confirm", JOB_ID)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID))
			.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static void expectError(ResultActions result, ResultMatcher status, ErrorType type, String snippet,
			String codeDescription) throws Exception {
		result.andExpect(status)
			.andExpect(jsonPath("$.result").value("ERROR"))
			.andExpect(jsonPath("$.error.code").value(type.getCode()))
			.andExpect(jsonPath("$.error.message").value(type.getMessage()))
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
