package kang20.ytcreator.api.auth;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.api.auth.controller.AuthController;
import kang20.ytcreator.domain.auth.model.ExchangeResult;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@AutoConfigureMockMvc
class AuthLoginFlowTest extends ContextTest {

	private static final String CODE_LOGIN_PATH = "/api/v2/auth/login";

	private static final String REJECTED_CODE = "rejected-auth-code";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AuthService authService;

	@Test
	@Verification("auth-066")
	@DisplayName("교환에 실패한 인증 코드 로그인에 기존 사용자의 익명키가 실려 있어도 그 사용자로 로그인되지 않는다")
	void 교환_실패는_실린_익명키로_로그인하지_않는다() throws Exception {
		String key = AnonymousKeyFixture.unique("flow-fallback");
		authService.loginByCode(key);
		when(tossAnonymousKeyClient.exchange(REJECTED_CODE)).thenReturn(ExchangeResult.invalidCode());

		ResultActions result = mockMvc.perform(post(CODE_LOGIN_PATH)
			.header(AuthController.ANONYMOUS_KEY_HEADER, key)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"code\": \"" + REJECTED_CODE + "\", \"anonymousKey\": \"" + key + "\" }"));

		result.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_007"))
			.andExpect(jsonPath("$.data").isEmpty());
	}

	@Test
	@Verification("auth-075")
	@DisplayName("토스가 한도 초과로 재시도 시간을 주면 로그인 응답의 Retry-After 와 본문에 그 시간이 실린다")
	void 한도_초과의_재시도_시간이_응답에_실린다() throws Exception {
		when(tossAnonymousKeyClient.exchange(REJECTED_CODE)).thenReturn(ExchangeResult.rateLimited(12L));

		ResultActions result = mockMvc.perform(post(CODE_LOGIN_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"code\": \"" + REJECTED_CODE + "\" }"));

		result.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AUTH_008"))
			.andExpect(header().string(HttpHeaders.RETRY_AFTER, "12"))
			.andExpect(jsonPath("$.error.data.retryAfterSeconds").value(12));
	}

	@Test
	@Verification("auth-069")
	@DisplayName("인증 필요 경로는 토스를 부르지 않고, 토스가 응답하지 않아도 동작한다")
	void 인증_필요_경로는_토스를_부르지_않는다() throws Exception {
		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("flow-no-toss"));
		tossIsDown();

		ResultActions result = mockMvc.perform(get("/api/v1/users/me")
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + login.accessToken()));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nickname").value(login.nickname()));
		verify(tossAnonymousKeyClient, never()).exchange(anyString());
	}

	@Test
	@Verification("auth-069")
	@DisplayName("토큰 갱신은 토스를 부르지 않고, 토스가 응답하지 않아도 새 쌍을 준다")
	void 토큰_갱신은_토스를_부르지_않는다() throws Exception {
		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("flow-refresh-no-toss"));
		tossIsDown();

		ResultActions result = mockMvc.perform(post("/api/v1/auth/refresh")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"refreshToken\": \"" + login.refreshToken() + "\" }"));

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
		verify(tossAnonymousKeyClient, never()).exchange(anyString());
	}

	private void tossIsDown() {
		clearInvocations(tossAnonymousKeyClient);
		when(tossAnonymousKeyClient.exchange(anyString())).thenReturn(ExchangeResult.unavailable());
	}
}
