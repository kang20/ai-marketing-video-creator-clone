package kang20.ytcreator.api.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.requestHeaders;
import static org.springframework.restdocs.headers.HeaderDocumentation.responseHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.http.HttpHeaders;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.domain.auth.service.MyInfoService;
import kang20.ytcreator.domain.auth.model.MyInfo;
import static org.mockito.ArgumentMatchers.eq;

import kang20.ytcreator.ControllerTest;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.domain.auth.model.TokenPair;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.error.RetryAfter;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AuthController.class)
class AuthControllerTest extends ControllerTest {

	private static final String LOGIN_PATH = "/api/v1/auth/login";

	private static final String REFRESH_PATH = "/api/v1/auth/refresh";

	private static final String CODE_LOGIN_PATH = "/api/v2/auth/login";

	private static final String AUTH_CODE = "one-time-auth-code";

	private static final LocalDateTime REGISTERED_AT = LocalDateTime.of(2026, 8, 11, 10, 30, 0);

	private static final String ACCESS = "eyJhbGciOiJIUzI1NiJ9.doc-access";

	private static final String REFRESH = "AAAA-doc-refresh";

	private static final String NICKNAME = "빠른다람쥐4821";

	private static final UserContext USER = new UserContext(1L);

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private MyInfoService myInfoService;

	@Test
	@Verification("auth-059")
	@DisplayName("내 정보 조회는 200 으로 닉네임과 처음 등록된 시각을 답한다")
	void 내_정보_조회는_200_이다() throws Exception {
		when(myInfoService.find(eq(USER)))
			.thenReturn(new MyInfo("빠른다람쥐4821", LocalDateTime.of(2026, 8, 11, 10, 30, 0)));

		ResultActions result = findMe();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nickname").value("빠른다람쥐4821"))
			.andExpect(jsonPath("$.data.registeredAt").value("2026-08-11T10:30:00"))
			.andDo(document("auth-me",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(HttpHeaders.AUTHORIZATION).description("Bearer access 토큰")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.nickname")
						.description("서버가 등록 때 만든 닉네임(형용사 · 명사 · 숫자). 사용자마다 다르고 바뀌지 않는다"),
					fieldWithPath("data.registeredAt").description("처음 등록된 시각"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("auth-060")
	@DisplayName("내 정보 응답에는 사용자 식별자 · 익명키 · 권한이 없다")
	void 내_정보에는_식별자_익명키_권한이_없다() throws Exception {
		when(myInfoService.find(eq(USER)))
			.thenReturn(new MyInfo("빠른다람쥐4821", LocalDateTime.of(2026, 8, 11, 10, 30, 0)));

		ResultActions result = findMe();

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.userId").doesNotExist())
			.andExpect(jsonPath("$.data.anonymousKey").doesNotExist())
			.andExpect(jsonPath("$.data.role").doesNotExist());
	}

	@Test
	@Verification({"auth-024", "auth-033"})
	@DisplayName("refresh 는 게이트 밖에서 새 토큰 쌍을 준다 — 요청에 쓴 refresh 는 그 순간 폐기된다")
	void 갱신하면_새_토큰_쌍을_준다() throws Exception {
		when(authService.refresh("AAAA-current-refresh"))
			.thenReturn(new TokenPair("eyJhbGciOiJIUzI1NiJ9.doc-access", "BBBB-next-refresh"));

		ResultActions result = refresh("{ \"refreshToken\": \"AAAA-current-refresh\" }");

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data.accessToken").value("eyJhbGciOiJIUzI1NiJ9.doc-access"))
			.andExpect(jsonPath("$.data.refreshToken").value("BBBB-next-refresh"))
			.andDo(document("auth-refresh",
				requestPreprocessor(), responsePreprocessor(),
				requestFields(fieldWithPath("refreshToken")
					.description("보관 중인 refresh 원문 — 본문이 곧 자격 증명이다(Authorization 불필요)."
						+ " 이 요청이 성공하는 순간 이 값은 폐기된다(회전)")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.accessToken")
						.description("새 JWT(30분). 이후 전 API 의 Authorization: Bearer 로 쓴다"),
					fieldWithPath("data.refreshToken")
						.description("새 refresh(30일). 기존 값을 이걸로 교체해 로컬에만 보관한다"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("auth-032")
	@DisplayName("만료·미존재·재사용된 refresh 는 401 AUTH_005 다 — 부트스트랩 재로그인")
	void 무효_refresh_는_AUTH_005_다() throws Exception {
		when(authService.refresh(anyString())).thenThrow(new CoreException(ErrorType.INVALID_REFRESH_TOKEN));

		ResultActions result = refresh("{ \"refreshToken\": \"already-rotated-or-expired\" }");

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.result").value("ERROR"))
			.andExpect(jsonPath("$.error.code").value("AUTH_005"))
			.andExpect(jsonPath("$.error.message").value(ErrorType.INVALID_REFRESH_TOKEN.getMessage()))
			.andDo(document("auth-refresh-fail-invalid",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code")
						.description("AUTH_005 — 만료·미존재·이미 회전된 토큰의 재사용. 부트스트랩(§6-1)으로"
							+ " 재로그인한다(익명키는 SDK 가 늘 주므로 마찰 없음). 재사용은 서버가 탈취"
							+ " 신호로 보고 이 사용자의 refresh 전부를 폐기한 상태다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@Verification("auth-051")
	@DisplayName("refreshToken 이 비어 있으면 400 COMMON_001 이다 — AUTH_005 와 축이 다르다")
	void 빈_refreshToken_은_COMMON_001_이다() throws Exception {
		String emptyRefresh = "{ \"refreshToken\": \"\" }";

		ResultActions result = refresh(emptyRefresh);

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
	}

	@Test
	@Verification({"auth-007", "auth-057"})
	@DisplayName("부트스트랩은 등록 결과와 토큰 쌍을 한 응답으로 준다 — userId 는 싣지 않는다")
	void 로그인하면_등록_결과와_토큰_쌍을_준다() throws Exception {
		when(authService.loginByAnonymousKey(AnonymousKeyFixture.VALID))
			.thenReturn(new LoginResult(false, REGISTERED_AT, 42L, NICKNAME, ACCESS, REFRESH));

		MvcResult result = login(AnonymousKeyFixture.VALID)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data.newUser").value(false))
			.andExpect(jsonPath("$.data.registeredAt").value("2026-08-11T10:30:00"))
			.andExpect(jsonPath("$.data.nickname").value(NICKNAME))
			.andExpect(jsonPath("$.data.auth.accessToken").value(ACCESS))
			.andExpect(jsonPath("$.data.auth.refreshToken").value(REFRESH))
			.andExpect(jsonPath("$.data.userId").doesNotExist())
			.andDo(document("auth-login",
				requestPreprocessor(), responsePreprocessor(),
				requestHeaders(headerWithName(AuthController.ANONYMOUS_KEY_HEADER)
					.description("익명키 — SDK getAnonymousKey() 값. 이 엔드포인트에서만 받는다."
						+ " 구버전 입구라 이미 등록된 사용자만 로그인된다(새 사용자는 /api/v2/auth/login)")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.newUser").description("원문 로그인은 등록하지 않으므로 늘 false"),
					fieldWithPath("data.registeredAt").description("처음 등록된 시각. 다시 로그인해도 바뀌지 않는다"),
					fieldWithPath("data.nickname")
						.description("서버가 등록 때 만든 닉네임(형용사 · 명사 · 숫자). 사용자마다 다르고 바뀌지 않는다"),
					fieldWithPath("data.auth.accessToken")
						.description("JWT(30분). 이후 API 의 Authorization: Bearer 로 보낸다. 만료(AUTH_004)면 갱신한다"),
					fieldWithPath("data.auth.refreshToken")
						.description("갱신용 값(30일 · 회전). 로그인할 때마다 새로 발급되고 기존 값은 폐기되지 않는다"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))))
			.andReturn();

		assertThat(result.getResponse().getContentAsString()).doesNotContain(AnonymousKeyFixture.VALID);
	}

	@Test
	@DisplayName("익명키 헤더가 없으면 401 AUTH_001 이다 — 프론트는 SDK 1회 재호출")
	void 익명키_헤더가_없으면_AUTH_001_이다() throws Exception {
		ResultActions result = mockMvc.perform(post(LOGIN_PATH));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"))
			.andDo(document("auth-login-fail-missing-key",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_001 — 익명키 없음. getAnonymousKey() 재호출 후 1회 재시도"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@Verification("auth-011")
	@DisplayName("공백 익명키는 헤더 없음과 동일 취급 — 401 AUTH_001")
	void 공백_익명키는_AUTH_001_이다() throws Exception {
		ResultActions result = login(AnonymousKeyFixture.BLANK);

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_001"));
	}

	@Test
	@Verification("auth-012")
	@DisplayName("형식이 틀린 익명키는 401 AUTH_002 다 — 재시도 무익, 안내 후 종료")
	void 상한을_넘는_익명키는_AUTH_002_다() throws Exception {
		ResultActions result = login(AnonymousKeyFixture.tooLong());

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_002"))
			.andDo(document("auth-login-fail-malformed-key",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_002 — 형식 위반. AUTH_001 과 달리 재시도해도 같다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@Verification("auth-013")
	@DisplayName("상한 길이 정각의 익명키는 형식 검증을 통과한다")
	void 상한_길이_정각의_익명키는_통과한다() throws Exception {
		String atMax = AnonymousKeyFixture.atMaxLength();
		when(authService.loginByAnonymousKey(atMax)).thenReturn(new LoginResult(false, REGISTERED_AT, 42L, NICKNAME, ACCESS, REFRESH));

		ResultActions result = login(atMax);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.auth.accessToken").value(ACCESS));
	}

	@Test
	@Verification("auth-080")
	@DisplayName("원문 로그인에 처음 보는 익명키가 오면 401 AUTH_009 다")
	void 원문_로그인의_처음_보는_익명키는_AUTH_009_다() throws Exception {
		when(authService.loginByAnonymousKey(AnonymousKeyFixture.VALID))
			.thenThrow(new CoreException(ErrorType.UNKNOWN_ANONYMOUS_KEY));

		ResultActions result = login(AnonymousKeyFixture.VALID);

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_009"))
			.andDo(document("auth-login-fail-unknown-key",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_009 — 등록되지 않은 익명키. 원문 로그인은 새 사용자를"
						+ " 등록하지 않는다. 인증 코드 로그인(/api/v2/auth/login)으로 들어온다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@Verification({"auth-063", "auth-007", "auth-057"})
	@DisplayName("인증 코드 로그인은 원문 로그인과 같은 응답으로 등록 결과와 토큰 쌍을 준다")
	void 인증_코드_로그인은_등록_결과와_토큰_쌍을_준다() throws Exception {
		when(authService.loginByCode(AUTH_CODE))
			.thenReturn(new LoginResult(true, REGISTERED_AT, 42L, NICKNAME, ACCESS, REFRESH));

		ResultActions result = loginByCode(codeBody(AUTH_CODE));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.result").value("SUCCESS"))
			.andExpect(jsonPath("$.data.newUser").value(true))
			.andExpect(jsonPath("$.data.registeredAt").value("2026-08-11T10:30:00"))
			.andExpect(jsonPath("$.data.nickname").value(NICKNAME))
			.andExpect(jsonPath("$.data.auth.accessToken").value(ACCESS))
			.andExpect(jsonPath("$.data.auth.refreshToken").value(REFRESH))
			.andExpect(jsonPath("$.data.userId").doesNotExist())
			.andDo(document("auth-login-code",
				requestPreprocessor(), responsePreprocessor(),
				requestFields(fieldWithPath("code")
					.description("SDK createAnonymousKeyAuthCode() 로 받은 일회용 인증 코드(300초 · 1회). 본문에만 싣는다."
						+ " 익명키 원문은 보내지 않는다")),
				responseFields(
					fieldWithPath("result").description("SUCCESS"),
					fieldWithPath("data.newUser").description("이번 로그인으로 등록됐으면 true — 온보딩 분기"),
					fieldWithPath("data.registeredAt").description("처음 등록된 시각. 다시 로그인해도 바뀌지 않는다"),
					fieldWithPath("data.nickname")
						.description("서버가 등록 때 만든 닉네임(형용사 · 명사 · 숫자). 사용자마다 다르고 바뀌지 않는다"),
					fieldWithPath("data.auth.accessToken")
						.description("JWT(30분). 이후 API 의 Authorization: Bearer 로 보낸다. 만료(AUTH_004)면 갱신한다"),
					fieldWithPath("data.auth.refreshToken")
						.description("갱신용 값(30일 · 회전). 로그인할 때마다 새로 발급되고 기존 값은 폐기되지 않는다"),
					fieldWithPath("error").type(JsonFieldType.NULL).description("성공이면 null"))));
	}

	@Test
	@Verification("auth-067")
	@DisplayName("토스가 코드 무효로 답한 인증 코드 로그인은 401 AUTH_007 이다")
	void 코드_무효는_AUTH_007_이다() throws Exception {
		when(authService.loginByCode(AUTH_CODE)).thenThrow(new CoreException(ErrorType.INVALID_AUTH_CODE));

		ResultActions result = loginByCode(codeBody(AUTH_CODE));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_007"))
			.andExpect(header().doesNotExist(HttpHeaders.RETRY_AFTER))
			.andDo(document("auth-login-code-fail-invalid-code",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_007 — 인증 코드 무효(만료 · 이미 씀 · 다른 미니앱)."
						+ " 같은 코드로 재시도하지 말고 SDK 로 새 코드를 받아 다시 로그인한다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 이 오류는 없다"))));
	}

	@Test
	@Verification({"auth-068", "auth-074", "auth-075"})
	@DisplayName("토스가 한도 초과로 재시도 시간을 주면 503 AUTH_008 에 Retry-After 와 재시도 초가 실린다")
	void 한도_초과는_재시도_시간을_싣는다() throws Exception {
		when(authService.loginByCode(AUTH_CODE))
			.thenThrow(new CoreException(ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE, new RetryAfter(30L)));

		ResultActions result = loginByCode(codeBody(AUTH_CODE));

		result.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AUTH_008"))
			.andExpect(header().string(HttpHeaders.RETRY_AFTER, "30"))
			.andExpect(jsonPath("$.error.data.retryAfterSeconds").value(30))
			.andDo(document("auth-login-code-fail-rate-limited",
				requestPreprocessor(), responsePreprocessor(),
				responseHeaders(headerWithName(HttpHeaders.RETRY_AFTER)
					.description("재시도까지 기다릴 초. 토스가 한도 초과로 시간을 준 경우에만 실린다")),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_008 — 토스 사정(한도 초과 · 오류 · 무응답)으로 로그인 실패."
						+ " 한도 초과든 오류든 같은 코드다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data.retryAfterSeconds")
						.description("재시도까지 기다릴 초 — Retry-After 와 같은 값. 그 뒤 SDK 로 새 코드를 받아 다시 로그인한다"))));
	}

	@Test
	@Verification({"auth-068", "auth-074", "auth-075"})
	@DisplayName("재시도 시간이 없는 토스 사정 실패는 503 AUTH_008 이고 Retry-After 와 재시도 초가 없다")
	void 토스_사정_실패는_AUTH_008_이다() throws Exception {
		when(authService.loginByCode(AUTH_CODE))
			.thenThrow(new CoreException(ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE));

		ResultActions result = loginByCode(codeBody(AUTH_CODE));

		result.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AUTH_008"))
			.andExpect(header().doesNotExist(HttpHeaders.RETRY_AFTER))
			.andExpect(jsonPath("$.error.data").isEmpty())
			.andDo(document("auth-login-code-fail-unavailable",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("AUTH_008 — 토스 사정(오류 · 무응답 · 제한 시간 초과)으로 로그인 실패."
						+ " 잠시 뒤 SDK 로 새 코드를 받아 다시 로그인한다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").type(JsonFieldType.NULL).description("부가 정보 — 재시도 시간이 없으면 null"))));
	}

	@Test
	@Verification("auth-066")
	@DisplayName("교환에 실패한 인증 코드 로그인에 익명키 헤더가 함께 실려도 원문 로그인으로 대신하지 않는다")
	void 교환_실패는_원문_익명키로_대신하지_않는다() throws Exception {
		when(authService.loginByCode(AUTH_CODE)).thenThrow(new CoreException(ErrorType.INVALID_AUTH_CODE));

		ResultActions result = mockMvc.perform(post(CODE_LOGIN_PATH)
			.header(AuthController.ANONYMOUS_KEY_HEADER, AnonymousKeyFixture.VALID)
			.contentType(MediaType.APPLICATION_JSON)
			.content(codeBody(AUTH_CODE)));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_007"));
		verify(authService, never()).loginByAnonymousKey(anyString());
	}

	@Test
	@Verification("auth-070")
	@DisplayName("비어 있거나 공백뿐인 인증 코드는 400 COMMON_001 이고 로그인을 부르지 않는다")
	void 빈_인증_코드는_COMMON_001_이다() throws Exception {
		ResultActions result = loginByCode(codeBody("   "));

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"))
			.andDo(document("auth-login-code-fail-missing-code",
				requestPreprocessor(), responsePreprocessor(),
				responseFields(
					fieldWithPath("result").description("ERROR"),
					fieldWithPath("data").type(JsonFieldType.NULL).description("실패면 null"),
					fieldWithPath("error.code").description("COMMON_001 — 본문의 code 가 없거나 비었거나 공백뿐이다."
						+ " 토스에 묻지 않는다"),
					fieldWithPath("error.message").description("안내 문구"),
					fieldWithPath("error.data").description("부가 정보 — 검증 메시지"))));
		verify(authService, never()).loginByCode(any());
	}

	@Test
	@Verification("auth-076")
	@DisplayName("인증 코드를 쿼리에 싣고 본문이 없으면 인증 코드가 없는 것과 같이 400 COMMON_001 이다")
	void 쿼리의_인증_코드는_받지_않는다() throws Exception {
		ResultActions result = mockMvc.perform(post(CODE_LOGIN_PATH).param("code", AUTH_CODE));

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verify(authService, never()).loginByCode(any());
	}

	@Test
	@Verification("auth-076")
	@DisplayName("인증 코드를 헤더에 싣고 본문에 code 가 없으면 인증 코드가 없는 것과 같이 400 COMMON_001 이다")
	void 헤더의_인증_코드는_받지_않는다() throws Exception {
		ResultActions result = mockMvc.perform(post(CODE_LOGIN_PATH)
			.header("code", AUTH_CODE)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{}"));

		result.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("COMMON_001"));
		verify(authService, never()).loginByCode(any());
	}

	private ResultActions loginByCode(String body) throws Exception {
		return mockMvc.perform(post(CODE_LOGIN_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private static String codeBody(String code) {
		return "{ \"code\": \"" + code + "\" }";
	}

	private ResultActions login(String anonymousKey) throws Exception {
		return mockMvc.perform(post(LOGIN_PATH).header(AuthController.ANONYMOUS_KEY_HEADER, anonymousKey));
	}

	private ResultActions refresh(String body) throws Exception {
		return mockMvc.perform(post(REFRESH_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions findMe() throws Exception {
		return mockMvc.perform(RestDocumentationRequestBuilders.get("/api/v1/users/me")
			.header(HttpHeaders.AUTHORIZATION, bearer(USER.userId())));
	}
}
