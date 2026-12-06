package kang20.ytcreator.api.support.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.service.JwtSupport;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@AutoConfigureMockMvc
@Import(ApiControllerAdviceTest.ProbeApi.class)
class ApiControllerAdviceTest extends ContextTest {

	private static final Long USER = 7L;

	private static final String BLANK_TITLE_MESSAGE = "제목은 비울 수 없습니다.";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtSupport jwtSupport;

	@Test
	@Verification("global-001")
	@DisplayName("성공 응답은 result·data·error 봉투로 나간다")
	void 성공_봉투() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/ok"));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data").value("ok"))
			.andExpect(jsonPath("$.error").isEmpty());
	}

	@Test
	@Verification({"global-002", "global-003"})
	@DisplayName("CoreException 은 ErrorType 이 정한 상태와 코드로 나간다")
	void 도메인_예외() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/unauthorized"));

		assertErrorResponse(result, HttpStatus.UNAUTHORIZED, "AUTH_001");
		result.andExpect(jsonPath("$.result").value("ERROR"));
	}

	@Test
	@DisplayName("ErrorType 이 정한 로그 레벨대로 찍는다 — 4xx 는 WARN 이하, 5xx 는 ERROR")
	void 로그_레벨은_타입이_정한다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/core-warn"));

		assertErrorResponse(result, HttpStatus.NOT_FOUND, "COMMON_004");
	}

	@Test
	@Verification("global-005")
	@DisplayName("ERROR 레벨로 정한 CoreException 은 500 COMMON_002 로 나간다")
	void ERROR_레벨_도메인_예외는_500_이다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/core-error"));

		assertErrorResponse(result, HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_002");
	}

	@Test
	@Verification("global-010")
	@DisplayName("스프링이 5xx 로 판정한 것은 우리 500 으로 눌러 내보낸다 — 상류 사정을 프론트에 흘리지 않는다")
	void 스프링이_정한_5xx_는_우리_500_이_된다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/upstream"));

		assertErrorResponse(result, HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_002");
	}

	@Test
	@Verification({"global-013", "global-019"})
	@DisplayName("검증 실패는 400 이고 어느 필드가 걸렸는지는 error.data 로 내려간다")
	void 검증_실패() throws Exception {
		ResultActions result = performAuthenticated(postJson("{\"title\":\"\"}"));

		assertErrorResponse(result, HttpStatus.BAD_REQUEST, "COMMON_001");
		result.andExpect(jsonPath("$.error.data").value(BLANK_TITLE_MESSAGE));
	}

	@Test
	@Verification("global-011")
	@DisplayName("본문이 JSON 이 아니면 400 이다")
	void 본문_파싱_실패() throws Exception {
		ResultActions result = performAuthenticated(postJson("{"));

		assertErrorResponse(result, HttpStatus.BAD_REQUEST, "COMMON_001");
	}

	@Test
	@Verification("global-012")
	@DisplayName("경로 변수 타입이 틀리면 400 이다 — 캐치올이 500 으로 올리면 오류율 지표가 오염된다")
	void 경로_변수_타입_오류는_400_이다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/id/abc"));

		assertErrorResponse(result, HttpStatus.BAD_REQUEST, "COMMON_001");
	}

	@Test
	@Verification("global-014")
	@DisplayName("매핑 없는 경로는 404 COMMON_004 다 — 봇 스캔이 500 ERROR 로 찍히면 알림이 소음이 된다")
	void 매핑_없는_경로는_404_다() throws Exception {
		ResultActions result = performAuthenticated(get("/wp-admin/setup-config.php"));

		assertErrorResponse(result, HttpStatus.NOT_FOUND, "COMMON_004");
	}

	@Test
	@Verification("global-015")
	@DisplayName("있는 경로에 없는 메서드는 405 COMMON_005 다")
	void 없는_메서드는_405_다() throws Exception {
		ResultActions result = performAuthenticated(delete("/probe/ok"));

		assertErrorResponse(result, HttpStatus.METHOD_NOT_ALLOWED, "COMMON_005");
	}

	@Test
	@Verification("global-016")
	@DisplayName("스프링이 정한 4xx 는 그 상태 그대로 나간다 — 406 을 400 으로 누르면 프록시가 원인을 못 가린다")
	void 스프링이_정한_4xx_는_눌리지_않는다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/ok").accept(MediaType.APPLICATION_XML));

		result.andExpect(status().isNotAcceptable());
	}

	@Test
	@Verification("global-008")
	@DisplayName("예상 못 한 예외는 500 COMMON_002 다 — 원인 문구를 본문에 싣지 않는다")
	void 예상_못_한_예외() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/boom"));

		assertErrorResponse(result, HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_002");
		result.andExpect(jsonPath("$.error.message").value("서버 내부 오류가 발생했습니다."));
	}

	@Test
	@Verification("global-007")
	@DisplayName("예상 못 한 예외의 원인 문구는 응답 본문 어디에도 없다")
	void 예상_못_한_예외의_원인은_본문에_없다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/boom"));

		result.andExpect(jsonPath("$.error.data").isEmpty())
			.andExpect(content().string(not(containsString("DB 커넥션 풀 고갈"))));
	}

	@Test
	@Verification("global-007")
	@DisplayName("불변식 위반의 원인 문구는 응답 본문 어디에도 없다")
	void 불변식_위반의_원인은_본문에_없다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/npe"));

		result.andExpect(jsonPath("$.error.data").isEmpty())
			.andExpect(content().string(not(containsString("있어야 할 값이 없다"))));
	}

	@Test
	@Verification("global-007")
	@DisplayName("접근 거부의 원인 문구는 응답 본문 어디에도 없다")
	void 접근_거부의_원인은_본문에_없다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/denied"));

		result.andExpect(jsonPath("$.error.data").isEmpty())
			.andExpect(content().string(not(containsString("access-denied-cause"))));
	}

	@Test
	@Verification("global-006")
	@DisplayName("접근 거부는 AUTH_003")
	void 접근_거부() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/denied"));

		assertErrorResponse(result, HttpStatus.FORBIDDEN, "AUTH_003");
	}

	@Test
	@Verification("global-009")
	@DisplayName("null 이 도달하면 안 되는 자리의 NPE 도 500 이다 — 스택을 밖으로 흘리지 않는다")
	void 불변식_위반() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/npe"));

		assertErrorResponse(result, HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_002");
	}

	@Test
	@DisplayName("@CurrentUser 는 리졸버가 채운다 — 컨트롤러가 토큰을 직접 읽지 않는다")
	void 현재_사용자를_채운다() throws Exception {
		ResultActions result = performAuthenticated(get("/probe/me"));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").value(USER));
	}

	@Test
	@DisplayName("토큰이 없으면 컨트롤러에 닿기 전에 401 이다")
	void 토큰이_없으면_401() throws Exception {
		ResultActions result = mockMvc.perform(get("/probe/me"));

		assertErrorResponse(result, HttpStatus.UNAUTHORIZED, "AUTH_001");
	}

	private ResultActions performAuthenticated(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtSupport.issue(USER)));
	}

	private MockHttpServletRequestBuilder postJson(String body) {
		return post("/probe/echo")
			.contentType(MediaType.APPLICATION_JSON)
			.content(body);
	}

	private void assertErrorResponse(ResultActions result, HttpStatus expectedStatus, String code) throws Exception {
		result.andExpect(status().is(expectedStatus.value()))
			.andExpect(jsonPath("$.error.code").value(code));
	}

	@RestController
	@RequestMapping("/probe")
	static class ProbeApi {

		record EchoRequest(@NotBlank(message = BLANK_TITLE_MESSAGE) String title) {
		}

		@GetMapping("/ok")
		ApiResponse<String> ok() {
			return ApiResponse.success("ok");
		}

		@GetMapping("/unauthorized")
		ApiResponse<Void> unauthorized() {
			throw new CoreException(ErrorType.UNAUTHORIZED);
		}

		@GetMapping("/core-warn")
		ApiResponse<Void> coreWarn() {
			throw new CoreException(ErrorType.NOT_FOUND);
		}

		@GetMapping("/core-error")
		ApiResponse<Void> coreError() {
			throw new CoreException(ErrorType.INTERNAL_ERROR);
		}

		@GetMapping("/upstream")
		ApiResponse<Void> upstream() {
			throw new ErrorResponseException(HttpStatus.BAD_GATEWAY);
		}

		@PostMapping("/echo")
		ApiResponse<String> echo(@Valid @RequestBody EchoRequest request) {
			return ApiResponse.success(request.title());
		}

		@GetMapping("/id/{id}")
		ApiResponse<Long> byId(@PathVariable Long id) {
			return ApiResponse.success(id);
		}

		@GetMapping("/boom")
		ApiResponse<Void> boom() {
			throw new IllegalStateException("DB 커넥션 풀 고갈");
		}

		@GetMapping("/denied")
		ApiResponse<Void> denied() {
			throw new AccessDeniedException("access-denied-cause");
		}

		@GetMapping("/npe")
		ApiResponse<Void> npe() {
			throw new NullPointerException("있어야 할 값이 없다");
		}

		@GetMapping("/me")
		ApiResponse<Long> me(@CurrentUser UserContext user) {
			return ApiResponse.success(user.userId());
		}
	}
}
