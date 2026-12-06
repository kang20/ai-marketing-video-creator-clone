package kang20.ytcreator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import kang20.ytcreator.domain.auth.service.JwtSupport;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.domain.auth.service.AnonymousKeyService;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

@AutoConfigureMockMvc
@Import(SecurityGateTest.ProbeEndpoint.class)
class SecurityGateTest extends ContextTest {

	private static final String PROTECTED_PATH = "/api/v1/gate-probe";

	private static final String PUBLIC_HEALTH = "/actuator/health";

	private static final String PUBLIC_PROMETHEUS = "/actuator/prometheus";

	private static final String ACTUATOR_ROOT = "/actuator";

	private static final String CODE_LOGIN_PATH = "/api/v2/auth/login";

	private static final String RAW_LOGIN_PATH = "/api/v1/auth/login";

	private static final String REFRESH_PATH = "/api/v1/auth/refresh";

	private static final String ALLOWED_ORIGIN = "http://localhost:5173";

	private static final String FORGED_SECRET = "forged-hs256-secret-0123456789abcdef!!!";

	private static final Long USER = 424_242L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtSupport jwtSupport;

	@Autowired
	private AnonymousKeyService anonymousKeyService;

	@Autowired
	private AuthService authService;

	@Value("${auth.jwt.secret}")
	private String secret;

	@TestConfiguration
	static class ProbeEndpoint {

		@Bean
		RouterFunction<ServerResponse> gateProbeRoute() {
			return RouterFunctions.route()
				.GET(PROTECTED_PATH, request -> ServerResponse.ok()
					.body(String.valueOf(
						SecurityContextHolder.getContext().getAuthentication().getPrincipal())))
				.build();
		}
	}

	@Test
	@Verification("auth-035")
	@DisplayName("공개 경로는 Authorization 헤더 없이 200 이다")
	void 공개경로_헤더_없음() throws Exception {
		ResultActions result = mockMvc.perform(get(PUBLIC_HEALTH));

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-035")
	@DisplayName("actuator 는 헬스체크만이 아니라 전체가 공개다 — 스크레이프 경로도 200")
	void 공개경로는_actuator_전체다() throws Exception {
		ResultActions result = mockMvc.perform(get(PUBLIC_PROMETHEUS));

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-035")
	@DisplayName("actuator 루트 경로도 토큰 없이 200 이다")
	void actuator_루트도_공개다() throws Exception {
		ResultActions result = mockMvc.perform(get(ACTUATOR_ROOT));

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-035")
	@DisplayName("인증 코드 로그인은 토큰 없이 통과해 로그인된다")
	void 인증_코드_로그인은_공개다() throws Exception {
		ResultActions result = mockMvc.perform(post(CODE_LOGIN_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"code\": \"" + AnonymousKeyFixture.unique("gate-code-login") + "\" }"));

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-035")
	@DisplayName("익명키 원문 로그인은 토큰 없이 통과해 로그인된다")
	void 원문_로그인은_공개다() throws Exception {
		String key = AnonymousKeyFixture.unique("gate-raw-login");
		authService.loginByCode(key);

		ResultActions result = mockMvc.perform(post(RAW_LOGIN_PATH).header("X-Anonymous-Key", key));

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-035")
	@DisplayName("토큰 갱신은 토큰 없이 통과한다")
	void 토큰_갱신은_공개다() throws Exception {
		String refreshToken = authService.loginByCode(AnonymousKeyFixture.unique("gate-refresh")).refreshToken();

		ResultActions result = mockMvc.perform(post(REFRESH_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"refreshToken\": \"" + refreshToken + "\" }"));

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-036")
	@DisplayName("공개 경로는 위조 토큰이 실려 있어도 무시하고 200 이다")
	void 공개경로_위조_토큰은_무시된다() throws Exception {
		ResultActions result = getWithAuthorization(PUBLIC_HEALTH, forgedBearer());

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-036")
	@DisplayName("공개 경로는 만료 토큰이 실려 있어도 200 이다")
	void 공개경로_만료_토큰도_무시된다() throws Exception {
		ResultActions result = getWithAuthorization(PUBLIC_HEALTH, expiredBearer());

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-036")
	@DisplayName("공개 경로는 정상 토큰이 있어도 200 이다")
	void 공개경로_정상_토큰() throws Exception {
		ResultActions result = getWithAuthorization(PUBLIC_HEALTH, bearer());

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("auth-034")
	@DisplayName("보호 경로는 Authorization 헤더가 없으면 401 AUTH_001 이다")
	void 보호경로_헤더_없음() throws Exception {
		ResultActions result = mockMvc.perform(get(PROTECTED_PATH));

		assertRejectedWith(result, ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("auth-034")
	@DisplayName("보호 경로에 공백 Authorization 을 보내면 401 AUTH_001 이다")
	void 보호경로_공백_헤더() throws Exception {
		ResultActions result = getWithAuthorization(PROTECTED_PATH, "   ");

		assertRejectedWith(result, ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("auth-016")
	@DisplayName("보호 경로에서 X-Anonymous-Key 는 자격 증명이 아니다 — 401 AUTH_001")
	void 보호경로_익명키는_무시된다() throws Exception {
		ResultActions result = mockMvc.perform(get(PROTECTED_PATH)
			.header("X-Anonymous-Key", "toss-anon-hash-0123456789abcdef"));

		assertRejectedWith(result, ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("보호 경로에 위조 서명 토큰을 보내면 401 AUTH_002 다")
	void 보호경로_위조_서명() throws Exception {
		ResultActions result = getWithAuthorization(PROTECTED_PATH, forgedBearer());

		assertRejectedWith(result, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("보호 경로에 JWT 형식이 아닌 Bearer 값을 보내면 401 AUTH_002 다")
	void 보호경로_형식_불량() throws Exception {
		ResultActions result = getWithAuthorization(PROTECTED_PATH, "Bearer not-a-jwt");

		assertRejectedWith(result, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("Bearer 가 아닌 인증 스킴은 401 AUTH_002 다")
	void 보호경로_다른_스킴() throws Exception {
		ResultActions result = getWithAuthorization(PROTECTED_PATH, "Basic dXNlcjpwdw==");

		assertRejectedWith(result, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("auth-039")
	@DisplayName("보호 경로에 만료 토큰을 보내면 AUTH_002 가 아니라 401 AUTH_004 다")
	void 보호경로_만료() throws Exception {
		ResultActions result = getWithAuthorization(PROTECTED_PATH, expiredBearer());

		assertRejectedWith(result, ErrorType.TOKEN_EXPIRED);
	}

	@Test
	@Verification("auth-037")
	@DisplayName("정상 토큰은 200 이고 요청 주체는 토큰의 userId 다 — DB 존재 확인은 하지 않는다")
	void 보호경로_정상_토큰() throws Exception {
		assertThat(anonymousKeyService.findAnonymousKey(USER)).isEmpty();

		ResultActions result = getWithAuthorization(PROTECTED_PATH, bearer());

		result.andExpect(status().isOk())
			.andExpect(content().string(String.valueOf(USER)));
	}

	@Test
	@Verification("auth-034")
	@DisplayName("열거되지 않은 경로는 기본이 인증 필요다 — 공개는 명시적 열거뿐이다")
	void 기본값은_인증_필요다() throws Exception {
		ResultActions result = mockMvc.perform(get("/api/v1/anything-else"));

		assertRejectedWith(result, ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("auth-040")
	@DisplayName("CORS preflight 는 토큰이 없어도 401 이 아니다")
	void preflight_는_게이트를_거치지_않는다() throws Exception {
		ResultActions result = preflightFrom(ALLOWED_ORIGIN);

		result.andExpect(status().isOk())
			.andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
	}

	@Test
	@Verification("auth-034")
	@DisplayName("preflight 를 열어도 실제 크로스 오리진 요청은 토큰 없이는 401 이다")
	void preflight_가_인증_구멍을_내지_않는다() throws Exception {
		ResultActions result = mockMvc.perform(get(PROTECTED_PATH).header("Origin", ALLOWED_ORIGIN));

		assertRejectedWith(result, ErrorType.UNAUTHORIZED);
	}

	@Test
	@DisplayName("허용되지 않은 오리진의 preflight 는 여전히 막힌다 — CORS 정책은 그대로다")
	void 허용되지_않은_오리진은_막힌다() throws Exception {
		ResultActions result = preflightFrom("http://evil.example.com");

		result.andExpect(status().isForbidden());
	}

	private ResultActions getWithAuthorization(String path, String authorization) throws Exception {
		return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, authorization));
	}

	private ResultActions preflightFrom(String origin) throws Exception {
		return mockMvc.perform(options(PROTECTED_PATH)
			.header("Origin", origin)
			.header("Access-Control-Request-Method", "GET"));
	}

	private void assertRejectedWith(ResultActions result, ErrorType errorType) throws Exception {
		result.andExpect(status().is(errorType.getStatus()))
			.andExpect(jsonPath("$.error.code").value(errorType.getCode()))
			.andExpect(jsonPath("$.error.message").value(errorType.getMessage()));
	}

	private String bearer() {
		return "Bearer " + jwtSupport.issue(USER);
	}

	private String expiredBearer() {
		Instant issuedAt = Instant.now().minus(Duration.ofMinutes(31));
		return "Bearer " + signedToken(secret, issuedAt);
	}

	private String forgedBearer() {
		return "Bearer " + signedToken(FORGED_SECRET, Instant.now());
	}

	private String signedToken(String signingSecret, Instant issuedAt) {
		return Jwts.builder()
			.subject(String.valueOf(USER))
			.issuedAt(Date.from(issuedAt))
			.expiration(Date.from(issuedAt.plus(Duration.ofMinutes(30))))
			.signWith(Keys.hmacShaKeyFor(signingSecret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
			.compact();
	}
}
