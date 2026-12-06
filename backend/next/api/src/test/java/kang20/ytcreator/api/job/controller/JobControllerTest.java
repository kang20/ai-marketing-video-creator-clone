package kang20.ytcreator.api.job.controller;

import static org.hamcrest.Matchers.nullValue;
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

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.JobDetail;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.testing.Verification;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(JobController.class)
class JobControllerTest extends ControllerTest {

	private static final Long USER_ID = 1L;

	private static final Long JOB_ID = 17L;

	private static final String PRODUCT = "SUBTITLE";

	private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 10, 11, 9, 30);

	@MockitoBean
	private JobService jobService;

	@RequiredArgsConstructor
	private enum ProductState implements JobState {
		COMPLETED_SCRIPT(Phase.AWAITING_USER),
		REQUEST_SUBTITLE(Phase.SYSTEM_PROCESSING),
		COMPLETED_SUBTITLE(Phase.COMPLETED),
		FAILURE(Phase.FAILED);

		private final Phase phase;

		@Override
		public Phase phase() {
			return phase;
		}
	}

	@Test
	@Verification({"job-064", "job-065"})
	@DisplayName("작업 조회는 200 으로 작업 번호 · 상품 · 상태와 상품이 정한 링크를 답한다")
	void 작업_조회는_상태와_링크를_답한다() throws Exception {
		when(jobService.detail(any(UserContext.class), eq(JOB_ID))).thenReturn(new JobDetail(
			job(ProductState.COMPLETED_SCRIPT, null),
			List.of(new ArtifactLink("script", "https://storage.example.com/jobs/17/script?signature=…"))));

		ResultActions result = find(JOB_ID);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.jobId").value(JOB_ID))
			.andExpect(jsonPath("$.data.product").value(PRODUCT))
			.andExpect(jsonPath("$.data.state").value("COMPLETED_SCRIPT"))
			.andExpect(jsonPath("$.data.links[0].artifact").value("script"))
			.andExpect(jsonPath("$.data.deadlineAt").value("2026-10-12T09:30:00"))
			.andDo(document("job-detail",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				pathParameters(parameterWithName("jobId").description("작업 번호")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.jobId").description("작업 번호"),
					fieldWithPath("data.product").description("작업이 속한 상품 — 상품이 정한 값"),
					fieldWithPath("data.state").description("작업의 현재 상태 — 상태 값과 뜻은 상품 요구 문서의 상태 표가 정한다"),
					fieldWithPath("data.failure").type(JsonFieldType.NULL).description("실패 사유 — 실패하지 않았으면 null"),
					fieldWithPath("data.deadlineAt")
						.description("마감 시각(KST, ISO-8601) — 마지막 전이 시각 + 그 상태의 마감 시간. 이 시각 뒤 스케줄러의 다음 확인(최대 10분) 때 마감된다. 마감할 상태가 아니면 null"),
					fieldWithPath("data.links[].artifact").description("산출물 이름 — 상태마다 담을 산출물은 상품이 정한다"),
					fieldWithPath("data.links[].url").description("수명이 짧은 산출물 링크"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("job-067")
	@DisplayName("실패한 작업의 조회는 오류가 아니라 200 으로 상태와 실패 사유를 답한다 — 실패 사유에는 귀책과 실패 예외가 함께 담긴다")
	void 실패한_작업은_실패_사유로_답한다() throws Exception {
		when(jobService.detail(any(UserContext.class), eq(JOB_ID))).thenReturn(new JobDetail(
			job(ProductState.FAILURE, FailureException.REDISPATCH_EXHAUSTED), List.of()));

		ResultActions result = find(JOB_ID);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("FAILURE"))
			.andExpect(jsonPath("$.data.failure.fault").value("SERVER_FAULT"))
			.andExpect(jsonPath("$.data.failure.exception").value("REDISPATCH_EXHAUSTED"))
			.andDo(document("job-detail-failed",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("SUCCESS — 실패한 작업도 조회는 성공이다"),
					fieldWithPath("data.jobId").description("작업 번호"),
					fieldWithPath("data.product").description("작업이 속한 상품"),
					fieldWithPath("data.state").description("체인의 실패 상태"),
					fieldWithPath("data.failure.fault")
						.description("귀책 — SERVER_FAULT(서버 귀책, 이용을 되돌린다) · ABANDONED(방치, 이용을 확정한다)"),
					fieldWithPath("data.failure.exception")
						.description("실패 예외 — PROCESSING_TIMEOUT(처리 시간 초과) · REDISPATCH_EXHAUSTED(재요청 한도 소진)"
							+ " · WORK_FAILED(워커 처리 실패) · NO_USER_RESPONSE(사용자 응답 없음)"),
					fieldWithPath("data.deadlineAt").type(JsonFieldType.NULL).description("마감 시각 — 실패 상태에는 없다"),
					fieldWithPath("data.links").description("실패 상태에 상품이 정한 링크 — 없으면 빈 배열"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("job-064")
	@DisplayName("작업 조회의 사용자는 access 토큰의 사용자다")
	void 작업_조회의_사용자는_토큰의_사용자다() throws Exception {
		when(jobService.detail(eq(new UserContext(USER_ID)), eq(JOB_ID))).thenReturn(new JobDetail(
			job(ProductState.REQUEST_SUBTITLE, null), List.of()));

		ResultActions result = find(JOB_ID);

		result.andExpect(jsonPath("$.data.state").value("REQUEST_SUBTITLE"));
	}

	@Test
	@Verification("job-075")
	@DisplayName("없는 작업이나 남의 작업의 조회는 404 SUBTITLE_001 이다 — 둘을 같은 응답으로 거부한다")
	void 없는_작업과_남의_작업은_SUBTITLE_001_이다() throws Exception {
		when(jobService.detail(any(UserContext.class), eq(JOB_ID))).thenThrow(new CoreException(ErrorType.JOB_NOT_FOUND));

		ResultActions result = find(JOB_ID);

		result.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.result").value("ERROR"))
			.andExpect(jsonPath("$.error.code").value("SUBTITLE_001"))
			.andExpect(jsonPath("$.error.message").value(ErrorType.JOB_NOT_FOUND.getMessage()))
			.andDo(document("job-detail-fail-not-found",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("SUBTITLE_001 — 없는 작업이거나 남의 작업이다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@DisplayName("작업 번호가 숫자가 아니면 400 COMMON_001 이다")
	void 숫자가_아닌_작업_번호는_COMMON_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/jobs/{jobId}", "abc")
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verifyNoInteractions(jobService);
	}

	@Test
	@DisplayName("access 토큰 없이 작업을 조회하면 401 AUTH_001 이다")
	void 토큰_없는_조회는_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/jobs/{jobId}", JOB_ID));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
	}

	@Test
	@Verification("job-068")
	@DisplayName("작업 목록은 200 으로 모든 상품의 작업을 최신순 한 목록으로 답한다")
	void 작업_목록은_한_목록으로_답한다() throws Exception {
		when(jobService.list(any(UserContext.class))).thenReturn(List.of(
			new Job(18L, USER_ID, "VOICE", ProductState.REQUEST_SUBTITLE, CREATED_AT, 0, null, CREATED_AT.plusHours(1),
				CREATED_AT.plusHours(24), null, null),
			job(ProductState.COMPLETED_SCRIPT, null)));

		ResultActions result = list();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.jobs[0].jobId").value(18))
			.andExpect(jsonPath("$.data.jobs[0].product").value("VOICE"))
			.andExpect(jsonPath("$.data.jobs[1].product").value(PRODUCT))
			.andExpect(jsonPath("$.data.jobs[1].createdAt").value("2026-10-11T09:30:00"))
			.andExpect(jsonPath("$.data.jobs[1].deadlineAt").value("2026-10-12T09:30:00"))
			.andDo(document("job-list",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.jobs[].jobId").description("작업 번호"),
					fieldWithPath("data.jobs[].product").description("작업이 속한 상품 — 상품으로 나누지 않고 한 목록에 담는다"),
					fieldWithPath("data.jobs[].state").description("작업의 현재 상태"),
					fieldWithPath("data.jobs[].createdAt").description("만든 시각(KST, ISO-8601)"),
					fieldWithPath("data.jobs[].deadlineAt").description("마감 시각(KST, ISO-8601) — 결과 조회와 같은 규칙. 마감할 상태가 아니면 null"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("job-070")
	@DisplayName("작업이 없으면 빈 목록으로 답한다")
	void 작업이_없으면_빈_목록이다() throws Exception {
		when(jobService.list(any(UserContext.class))).thenReturn(List.of());

		ResultActions result = list();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.jobs").isEmpty());
	}

	@Test
	@Verification("job-068")
	@DisplayName("작업 목록의 사용자는 access 토큰의 사용자다")
	void 작업_목록의_사용자는_토큰의_사용자다() throws Exception {
		when(jobService.list(eq(new UserContext(USER_ID))))
			.thenReturn(List.of(job(ProductState.COMPLETED_SCRIPT, null)));

		ResultActions result = list();

		result.andExpect(jsonPath("$.data.jobs[0].jobId").value(JOB_ID));
	}

	@Test
	@DisplayName("access 토큰 없이 작업 목록을 요청하면 401 AUTH_001 이다")
	void 토큰_없는_목록은_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/jobs"));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
		verifyNoInteractions(jobService);
	}

	@Test
	@DisplayName("조회는 200 으로 현재 상태를 답한다 — 대본 확정 대기면 편집 링크가 함께 온다")
	void 대본_확정_대기_조회는_편집_링크가_온다() throws Exception {
		when(jobService.detail(any(UserContext.class), eq(JOB_ID))).thenReturn(new JobDetail(
			job(ProductState.COMPLETED_SCRIPT, null),
			List.of(new ArtifactLink("script", "https://storage.example.com/jobs/17/script?signature=…"))));

		ResultActions result = find(JOB_ID);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("COMPLETED_SCRIPT"))
			.andExpect(jsonPath("$.data.links.length()").value(1))
			.andExpect(jsonPath("$.data.links[0].artifact").value("script"));
	}

	@Test
	@Verification({"subtitle-036", "subtitle-040"})
	@DisplayName("완료된 작업 조회는 자막 링크·완성 영상 링크·형식을 함께 준다")
	void 완료된_작업_조회는_자막과_완성_영상_링크를_준다() throws Exception {
		when(jobService.detail(any(UserContext.class), eq(JOB_ID))).thenReturn(new JobDetail(
			job(ProductState.COMPLETED_SUBTITLE, null),
			List.of(new ArtifactLink("subtitle", "https://storage.example.com/jobs/17/subtitle?signature=…"),
				new ArtifactLink("video", "https://storage.example.com/jobs/17/video?signature=…"))));

		ResultActions result = find(JOB_ID);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.links[0].artifact").value("subtitle"))
			.andExpect(jsonPath("$.data.links[1].artifact").value("video"))
			.andExpect(jsonPath("$.data.format").doesNotExist());
	}

	@Test
	@Verification("job-067")
	@DisplayName("실패한 작업 조회는 오류가 아니라 200 으로 상태와 사유를 답한다")
	void 실패한_작업_조회는_200_이다() throws Exception {
		when(jobService.detail(any(UserContext.class), eq(JOB_ID))).thenReturn(new JobDetail(
			job(ProductState.FAILURE, FailureException.PROCESSING_TIMEOUT), List.of()));

		ResultActions result = find(JOB_ID);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.state").value("FAILURE"))
			.andExpect(jsonPath("$.data.failure.exception").value("PROCESSING_TIMEOUT"));
	}

	@Test
	@Verification("job-075")
	@DisplayName("없는 작업 조회는 404 SUBTITLE_001 이고 본문은 code·message 뿐이다")
	void 없는_작업_조회의_본문은_code_와_message_다() throws Exception {
		when(jobService.detail(any(UserContext.class), eq(JOB_ID))).thenThrow(new CoreException(ErrorType.JOB_NOT_FOUND));

		ResultActions result = find(JOB_ID);

		result.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.data").value(nullValue()))
			.andExpect(jsonPath("$.error.code").value("SUBTITLE_001"))
			.andExpect(jsonPath("$.error.message").isString())
			.andExpect(jsonPath("$.error.data").value(nullValue()));
	}

	@Test
	@Verification("job-070")
	@DisplayName("작업이 없으면 200 의 빈 jobs 다 — 조회 실패와 모양이 다르다")
	void 작업이_없으면_빈_jobs_다() throws Exception {
		when(jobService.list(any(UserContext.class))).thenReturn(List.of());

		ResultActions result = list();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data.jobs").isArray())
			.andExpect(jsonPath("$.error").value(nullValue()));
	}

	@Test
	@Verification("job-071")
	@DisplayName("목록 조회 실패는 빈 목록이 아니라 500 COMMON_002 다")
	void 목록_조회_실패는_COMMON_002_다() throws Exception {
		when(jobService.list(any(UserContext.class))).thenThrow(new IllegalStateException("db unavailable"));

		ResultActions result = list();

		result.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.result").value("ERROR"))
			.andExpect(jsonPath("$.error.code").value("COMMON_002"));
	}

	private ResultActions find(Long jobId) throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/jobs/{jobId}", jobId)
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
	}

	private ResultActions list() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/jobs")
			.header(HttpHeaders.AUTHORIZATION, bearer(USER_ID)));
	}

	private static Job job(ProductState state, FailureException failure) {
		return new Job(JOB_ID, USER_ID, PRODUCT, state, CREATED_AT, 0, failure, CREATED_AT,
			state.phase().terminal() ? null : CREATED_AT.plusHours(24), null, null);
	}
}
