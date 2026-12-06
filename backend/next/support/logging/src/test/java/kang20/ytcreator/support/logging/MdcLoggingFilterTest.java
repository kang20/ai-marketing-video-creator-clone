package kang20.ytcreator.support.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class MdcLoggingFilterTest {

	private final MdcLoggingFilter filter = new MdcLoggingFilter();

	@AfterEach
	void 정리() {
		MDC.clear();
	}

	@Test
	@DisplayName("요청이 도는 동안 requestId 가 MDC 에 있고, 끝나면 지워진다")
	void 요청_동안만_번호가_있다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");

		String seen = requestIdSeenInChain(request);

		assertThat(seen).hasSize(8).matches("[0-9a-f]{8}");
	}

	@Test
	@DisplayName("요청이 끝나면 requestId 가 MDC 에서 지워진다")
	void 요청이_끝나면_번호를_지운다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");

		requestIdSeenInChain(request);

		assertRequestIdCleared();
	}

	@Test
	@DisplayName("요청마다 다른 번호를 준다 — 같으면 로그를 요청 단위로 못 가른다")
	void 요청마다_다른_번호다() throws Exception {
		MockHttpServletRequest firstRequest = new MockHttpServletRequest("GET", "/a");
		MockHttpServletRequest secondRequest = new MockHttpServletRequest("GET", "/b");

		String first = requestIdSeenInChain(firstRequest);
		String second = requestIdSeenInChain(secondRequest);

		assertThat(first).isNotEqualTo(second);
	}

	@Test
	@DisplayName("체인이 터져도 번호는 지워진다 — 예외 경로가 곧 로그를 봐야 하는 경로다")
	void 체인이_터져도_지운다() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/boom");

		catchThrowable(() -> filter.doFilter(request, new MockHttpServletResponse(), explodingChain()));

		assertRequestIdCleared();
	}

	@Test
	@DisplayName("체인이 던진 예외를 필터가 삼키지 않는다")
	void 체인의_예외를_삼키지_않는다() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/boom");

		Throwable thrown = catchThrowable(() -> filter.doFilter(request, new MockHttpServletResponse(), explodingChain()));

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@DisplayName("한 요청 안에서 두 번 타도 번호는 하나다(OncePerRequestFilter)")
	void 한_요청에_번호는_하나다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
		AtomicReference<String> outer = new AtomicReference<>();
		AtomicReference<String> inner = new AtomicReference<>();

		filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
			outer.set(MDC.get(RequestId.MDC_KEY));
			filter.doFilter(req, res, new MockFilterChain());
			inner.set(MDC.get(RequestId.MDC_KEY));
		});

		assertThat(inner.get()).isEqualTo(outer.get());
	}

	private String requestIdSeenInChain(MockHttpServletRequest request) throws Exception {
		AtomicReference<String> seen = new AtomicReference<>();
		filter.doFilter(request, new MockHttpServletResponse(),
			(req, res) -> seen.set(MDC.get(RequestId.MDC_KEY)));
		return seen.get();
	}

	private static FilterChain explodingChain() {
		return (request, response) -> {
			throw new IllegalStateException("DB 커넥션 풀 고갈");
		};
	}

	private static void assertRequestIdCleared() {
		assertThat(MDC.get(RequestId.MDC_KEY)).isNull();
	}
}
