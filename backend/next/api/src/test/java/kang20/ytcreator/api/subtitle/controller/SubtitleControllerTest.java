package kang20.ytcreator.api.subtitle.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.subtitle.model.SubtitleOpened;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.service.SubtitleService;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

@WebMvcTest(SubtitleController.class)
class SubtitleControllerTest extends ControllerTest {

	private static final Long USER_ID = 1L;

	private static final Long JOB_ID = 5L;

	private static final String UPLOAD_URL = "https://storage.example.com/jobs/5/source?signature=…";

	@MockitoBean
	private SubtitleService subtitleService;

	@Test
	@Verification("subtitle-034")
	@DisplayName("열기는 200 으로 작업 번호와 업로드 링크를 답한다")
	void 열기는_작업_번호와_업로드_링크를_답한다() throws Exception {
		when(subtitleService.open(any(UserContext.class))).thenReturn(new SubtitleOpened(JOB_ID, UPLOAD_URL));

		ResultActions result = open();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data.jobId").value(JOB_ID))
			.andExpect(jsonPath("$.data.uploadUrl").value(UPLOAD_URL))
			.andDo(document("subtitle-open",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION)
					.description("Bearer access 토큰 — 이 토큰의 사용자가 작업의 소유자가 된다")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.jobId").description("작업 번호 — 이후 모든 요청의 경로 변수"),
					fieldWithPath("data.uploadUrl").description("원본 업로드용 단명 링크. 업로드가 끝나면"
						+ " `POST /api/v1/jobs/subtitles/{jobId}/source` 로 업로드 완료를 알린다"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@DisplayName("열기의 사용자는 access 토큰의 사용자다")
	void 열기의_사용자는_토큰의_사용자다() throws Exception {
		when(subtitleService.open(eq(new UserContext(USER_ID)))).thenReturn(new SubtitleOpened(JOB_ID, UPLOAD_URL));

		ResultActions result = open();

		result.andExpect(jsonPath("$.data.jobId").value(JOB_ID));
	}

	@Test
	@DisplayName("이용권이 없으면 403 PAY_001 이다 — 결제 계열의 코드가 그대로 온다")
	void 이용권이_없으면_PAY_001_이다() throws Exception {
		when(subtitleService.open(any(UserContext.class))).thenThrow(new CoreException(ErrorType.ENTITLEMENT_UNAVAILABLE));

		ResultActions result = open();

		expectError(result, status().isForbidden(), ErrorType.ENTITLEMENT_UNAVAILABLE, "subtitle-open-fail-no-pass",
			"PAY_001 — 이용 가능한 이용권이 없다. 결제 화면으로 유도한다. 작업은 태어나지 않았다");
	}

	@Test
	@Verification("subtitle-042")
	@DisplayName("access 토큰 없이 작업을 열면 401 AUTH_001 이다")
	void 토큰_없는_열기는_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/subtitles"));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
		verifyNoInteractions(subtitleService);
	}

	@Test
	@Verification("subtitle-014")
	@DisplayName("원본 수신 확인은 200 으로 다음 상태를 답한다 — 재요청도 같은 응답이다")
	void 업로드_완료는_다음_상태를_답한다() throws Exception {
		when(subtitleService.completeUpload(any(UserContext.class), eq(JOB_ID))).thenReturn(SubtitleState.REQUEST_SCRIPT);

		ResultActions result = completeUpload();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("REQUEST_SCRIPT"))
			.andDo(document("subtitle-complete-upload",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				pathParameters(parameterWithName("jobId").description("열기 응답의 작업 번호")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.state").description("전이된 작업 상태 — REQUEST_SCRIPT. 이미 넘어간 작업이면 현재 상태 그대로."
						+ " 이후 화면 갱신은 작업 조회(폴링)로 한다"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("subtitle-017")
	@DisplayName("원본 실물이 확인되지 않으면 409 JOB_002 다")
	void 원본이_없으면_JOB_002_다() throws Exception {
		when(subtitleService.completeUpload(any(UserContext.class), eq(JOB_ID)))
			.thenThrow(new CoreException(ErrorType.JOB_STATE_MISMATCH));

		ResultActions result = completeUpload();

		expectError(result, status().isConflict(), ErrorType.JOB_STATE_MISMATCH, "subtitle-complete-upload-fail-not-uploaded",
			"JOB_002 — 원본이 저장소에 없다. 업로드를 마친 뒤 다시 요청한다");
	}

	@Test
	@DisplayName("없는 작업·남의 작업은 404 SUBTITLE_001 하나다")
	void 없는_작업과_남의_작업은_SUBTITLE_001_이다() throws Exception {
		when(subtitleService.completeUpload(any(UserContext.class), eq(JOB_ID)))
			.thenThrow(new CoreException(ErrorType.JOB_NOT_FOUND));

		ResultActions result = completeUpload();

		expectError(result, status().isNotFound(), ErrorType.JOB_NOT_FOUND, "subtitle-complete-upload-fail-not-found",
			"SUBTITLE_001 — 작업을 찾을 수 없다. 남의 작업도 같은 답이다(존재 비노출)");
	}

	@Test
	@Verification("subtitle-014")
	@DisplayName("확정은 200 으로 다음 상태를 답한다 — 재요청도 같은 모양이다(멱등)")
	void 확정은_다음_상태를_답한다() throws Exception {
		when(subtitleService.confirm(any(UserContext.class), eq(JOB_ID))).thenReturn(SubtitleState.REQUEST_SUBTITLE);

		ResultActions result = confirm();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("REQUEST_SUBTITLE"))
			.andDo(document("subtitle-confirm",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				pathParameters(parameterWithName("jobId").description("작업 번호")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.state").description("전이된 작업 상태 — REQUEST_SUBTITLE(자막 생성 의뢰). 빈 대본도 같다."
						+ " 대본 생성 완료가 아닌 작업이면 현재 상태 그대로"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@DisplayName("확정의 없는 작업·남의 작업은 404 SUBTITLE_001 이다")
	void 확정의_없는_작업은_SUBTITLE_001_이다() throws Exception {
		when(subtitleService.confirm(any(UserContext.class), eq(JOB_ID))).thenThrow(new CoreException(ErrorType.JOB_NOT_FOUND));

		ResultActions result = confirm();

		result.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("SUBTITLE_001"));
	}

	@Test
	@DisplayName("작업 번호가 숫자가 아닌 자막 요청은 400 COMMON_001 이다")
	void 숫자가_아닌_작업_번호는_COMMON_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/subtitles/{jobId}/confirm", "abc")
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(subtitleService);
	}

	@Test
	@DisplayName("토큰이 없으면 시큐리티 체인에서 401 AUTH_001 로 끝난다 — 컨트롤러까지 오지 않는다")
	void 토큰이_없으면_컨트롤러에_오지_않는다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/subtitles/{jobId}/confirm", JOB_ID));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
		verifyNoInteractions(subtitleService);
	}

	private ResultActions open() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/subtitles")
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
	}

	private ResultActions completeUpload() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/subtitles/{jobId}/source", JOB_ID)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
	}

	private ResultActions confirm() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.post("/api/v1/jobs/subtitles/{jobId}/confirm", JOB_ID)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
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
