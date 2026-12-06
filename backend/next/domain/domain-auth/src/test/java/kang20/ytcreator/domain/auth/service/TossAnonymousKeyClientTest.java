package kang20.ytcreator.domain.auth.service;

import static kang20.ytcreator.domain.auth.service.TossAnonymousKeyClient.EXCHANGE_PATH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;
import kang20.ytcreator.domain.auth.model.ExchangeResult;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TossAnonymousKeyClientTest {

	private static final String BASE_URL = "https://toss.test";

	private static final String CODE = "one-time-auth-code";

	private static final String ANON_KEY = "toss-anon-hash-0123456789abcdef";

	private MockRestServiceServer server;

	private TossAnonymousKeyClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
		server = MockRestServiceServer.bindTo(builder).build();
		client = new TossAnonymousKeyClient(builder.build());
	}

	@Test
	@Verification("auth-063")
	@DisplayName("성공 결과면 토스가 준 익명키를 돌려주고, 요청 본문에는 인증 코드가 실린다")
	void 성공_결과는_익명키를_돌려준다() {
		server.expect(requestTo(BASE_URL + EXCHANGE_PATH))
			.andExpect(method(HttpMethod.POST))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.code").value(CODE))
			.andRespond(withSuccess("""
				{"resultType":"SUCCESS","success":{"anonKey":"%s"}}
				""".formatted(ANON_KEY), MediaType.APPLICATION_JSON));

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.exchanged(ANON_KEY));
		server.verify();
	}

	@Test
	@Verification("auth-067")
	@DisplayName("토스가 4011 로 답하면 코드 무효다")
	void 오류_코드_4011_은_코드_무효다() {
		respond("""
			{"resultType":"FAIL","error":{"errorCode":"4011","reason":"invalid code"}}
			""");

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.invalidCode());
	}

	@Test
	@Verification("auth-075")
	@DisplayName("토스가 4095 와 재시도 시간을 주면 토스 사정 실패에 그 시간을 담는다")
	void 한도_초과는_재시도_시간을_담는다() {
		respond("""
			{"resultType":"FAIL","error":{"errorCode":"4095","reason":"too many requests","data":{"retryAfterSeconds":30}}}
			""");

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.rateLimited(30L));
		assertThat(result.outcome()).isEqualTo(ExchangeResult.Outcome.UNAVAILABLE);
	}

	@Test
	@Verification("auth-075")
	@DisplayName("4095 에 재시도 시간이 없으면 시간 없는 토스 사정 실패다")
	void 재시도_시간이_없는_한도_초과() {
		respond("""
			{"resultType":"FAIL","error":{"errorCode":4095,"reason":"too many requests"}}
			""");

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification("auth-072")
	@DisplayName("HTTP 200 이어도 코드 무효 · 한도 초과가 아닌 실패 결과는 토스 사정 실패다")
	void 그_밖의_실패_결과는_토스_사정_실패다() {
		respond("""
			{"resultType":"FAIL","error":{"errorCode":"5000","reason":"internal"}}
			""");

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification("auth-072")
	@DisplayName("결과 종류가 SUCCESS 도 FAIL 도 아니면 익명키가 실려 있어도 토스 사정 실패다")
	void 모르는_결과_종류는_토스_사정_실패다() {
		respond("""
			{"resultType":"PENDING","success":{"anonKey":"%s"},"error":{"errorCode":"4011"}}
			""".formatted(ANON_KEY));

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification("auth-072")
	@DisplayName("SUCCESS 인데 success 본문이 없으면 토스 사정 실패다")
	void 본문_없는_성공_결과는_토스_사정_실패다() {
		respond("""
			{"resultType":"SUCCESS","success":null}
			""");

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification("auth-068")
	@DisplayName("응답 본문이 없으면 토스 사정 실패다")
	void 응답_본문이_없으면_토스_사정_실패다() {
		server.expect(requestTo(BASE_URL + EXCHANGE_PATH)).andRespond(withNoContent());

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification({"auth-068", "auth-074"})
	@DisplayName("토스가 500 으로 답하면 토스 사정 실패다")
	void 서버_오류는_토스_사정_실패다() {
		server.expect(requestTo(BASE_URL + EXCHANGE_PATH)).andRespond(withServerError());

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification({"auth-068", "auth-074"})
	@DisplayName("토스가 400 으로 답하면 토스 사정 실패다")
	void 거절은_토스_사정_실패다() {
		server.expect(requestTo(BASE_URL + EXCHANGE_PATH)).andRespond(withBadRequest());

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification({"auth-073", "auth-074"})
	@DisplayName("교환 호출이 제한 시간을 넘으면 토스 사정 실패다")
	void 제한_시간_초과는_토스_사정_실패다() {
		server.expect(requestTo(BASE_URL + EXCHANGE_PATH)).andRespond(request -> {
			throw new SocketTimeoutException("Read timed out");
		});

		ExchangeResult result = client.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	@Test
	@Verification("auth-068")
	@DisplayName("교환 연동이 꺼져 있으면 토스를 부르지 않고 토스 사정 실패다")
	void 꺼져_있으면_토스_사정_실패다() {
		TossAnonymousKeyClient disabled = new TossAnonymousKeyClient((RestClient) null);

		ExchangeResult result = disabled.exchange(CODE);

		assertThat(result).isEqualTo(ExchangeResult.unavailable());
	}

	private void respond(String body) {
		server.expect(requestTo(BASE_URL + EXCHANGE_PATH))
			.andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
	}
}
