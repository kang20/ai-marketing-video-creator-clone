package kang20.ytcreator.api.support.auth;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.ObjectMapper;

class TokenAuthenticationEntryPointTest {

	private final TokenAuthenticationEntryPoint entryPoint = new TokenAuthenticationEntryPoint(new ObjectMapper());

	@Test
	@Verification("auth-034")
	@DisplayName("필터가 사유를 남기지 않았으면 AUTH_001 이다 — attribute 자체가 없는 경우도 '인증 없음'으로 본다")
	void 사유가_없으면_AUTH_001_이다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");

		MockHttpServletResponse response = commence(request);

		assertUnauthorizedWith(response, "AUTH_001");
	}

	@Test
	@DisplayName("거부 응답은 JSON 본문으로 낸다")
	void 거부_응답은_JSON_이다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");

		MockHttpServletResponse response = commence(request);

		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
	}

	@Test
	@Verification("auth-039")
	@DisplayName("필터가 남긴 사유를 그대로 낸다 — 만료는 AUTH_004 라 프론트가 갱신으로 간다")
	void 남긴_사유를_그대로_낸다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
		request.setAttribute(JwtAuthenticationFilter.DENIAL_ATTRIBUTE, ErrorType.TOKEN_EXPIRED);

		MockHttpServletResponse response = commence(request);

		assertUnauthorizedWith(response, "AUTH_004");
	}

	private MockHttpServletResponse commence(MockHttpServletRequest request) throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();
		entryPoint.commence(request, response, new InsufficientAuthenticationException("게이트 거부"));
		return response;
	}

	private static void assertUnauthorizedWith(MockHttpServletResponse response, String code) throws Exception {
		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentAsString())
			.contains("\"code\":\"" + code + "\"")
			.contains("\"result\":\"ERROR\"");
	}
}
