package kang20.ytcreator.domain.payment.service;

import static kang20.ytcreator.domain.payment.service.TossOrderClient.ORDER_STATUS_PATH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import kang20.ytcreator.domain.payment.model.TossOrderStatus;
import kang20.ytcreator.domain.payment.model.TossOrderStatus.OrderStatus;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TossOrderClientTest {

	private static final String BASE_URL = "https://toss.test";

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private static final String SKU = "ait.0000010000.af647449.3bd55cfd00.0000000475";

	private MockRestServiceServer server;

	private TossOrderClient client;

	private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
		server = MockRestServiceServer.bindTo(builder).build();
		client = new TossOrderClient(builder.build());
		logs.start();
		clientLogger().addAppender(logs);
	}

	@AfterEach
	void tearDown() {
		clientLogger().detachAppender(logs);
		logs.stop();
	}

	@Test
	@Verification("payment-038")
	@DisplayName("성공 봉투는 상태와 상품 코드를 그대로 옮기고, 요청 본문에는 원문 주문 식별자가 실린다")
	void 성공_봉투는_상태와_상품_코드를_옮긴다() {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH))
			.andExpect(method(HttpMethod.POST))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.orderId").value(ORDER_ID))
			.andRespond(withSuccess("""
				{"resultType":"SUCCESS","success":{"orderId":"%s","status":"PURCHASED","reason":null,
				"sku":"%s","statusDeterminedAt":"2026-08-14T12:00:00+09:00"}}
				""".formatted(ORDER_ID, SKU), MediaType.APPLICATION_JSON));

		TossOrderStatus status = client.statusOf(ORDER_ID);

		assertThat(status).isEqualTo(new TossOrderStatus(true, OrderStatus.PURCHASED, SKU));
		server.verify();
	}

	@Test
	@Verification("payment-018")
	@DisplayName("모르는 상태 문자열이 와도 ERROR 로 접는다 — 조용히 지급되지 않는다")
	void 모르는_상태는_ERROR_다() {
		respond("""
			{"resultType":"SUCCESS","success":{"status":"SOMETHING_NEW","sku":"%s"}}
			""".formatted(SKU));

		TossOrderStatus status = client.statusOf(ORDER_ID);

		assertThat(status.grantable()).isFalse();
	}

	@Test
	@Verification("payment-021")
	@DisplayName("resultType 이 SUCCESS 가 아니면 HTTP 200 이어도 확인 실패다")
	void 실패_봉투는_확인_실패다() {
		respond("""
			{"resultType":"FAIL","error":{"errorCode":"4000","reason":"invalid"},"success":null}
			""");

		TossOrderStatus status = client.statusOf(ORDER_ID);

		assertThat(status).isEqualTo(TossOrderStatus.unavailable());
	}

	@Test
	@Verification("payment-021")
	@DisplayName("SUCCESS 봉투인데 success 본문이 없으면 확인 실패다")
	void 본문_없는_성공_봉투는_확인_실패다() {
		respond("""
			{"resultType":"SUCCESS","success":null}
			""");

		TossOrderStatus status = client.statusOf(ORDER_ID);

		assertThat(status).isEqualTo(TossOrderStatus.unavailable());
	}

	@Test
	@Verification("payment-021")
	@DisplayName("응답 본문이 아예 없으면 확인 실패다")
	void 응답_본문이_없으면_확인_실패다() {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH)).andRespond(withNoContent());

		TossOrderStatus status = client.statusOf(ORDER_ID);

		assertThat(status).isEqualTo(TossOrderStatus.unavailable());
	}

	@Test
	@Verification("payment-021")
	@DisplayName("토스가 5xx 로 답해도 예외가 새지 않고 확인 실패로 접힌다")
	void 서버_오류는_확인_실패다() {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH)).andRespond(withServerError());

		TossOrderStatus status = client.statusOf(ORDER_ID);

		assertThat(status).isEqualTo(TossOrderStatus.unavailable());
	}

	@Test
	@Verification("payment-021")
	@DisplayName("토스가 4xx 로 거절해도 예외가 새지 않고 확인 실패로 접힌다")
	void 거절은_확인_실패다() {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

		TossOrderStatus status = client.statusOf(ORDER_ID);

		assertThat(status).isEqualTo(TossOrderStatus.unavailable());
	}

	@Test
	@Verification("payment-024")
	@DisplayName("비활성(enabled=false)이면 토스를 부르지 않고 확인 실패로 답한다")
	void 비활성이면_확인_실패다() {
		TossOrderClient disabled = new TossOrderClient((RestClient) null);

		TossOrderStatus status = disabled.statusOf(ORDER_ID);

		assertThat(status).isEqualTo(TossOrderStatus.unavailable());
	}

	@Test
	@DisplayName("토스의 4xx 거절은 ERROR 로 남긴다 — 우리 설정 문제라 사람이 고쳐야 한다")
	void 거절은_ERROR_로_남긴다() {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

		client.statusOf(ORDER_ID);

		assertThat(levels()).containsExactly(Level.ERROR);
	}

	@Test
	@DisplayName("토스의 5xx 는 WARN 으로 남긴다 — 일시 장애는 복원이 다시 요청한다")
	void 서버_오류는_WARN_으로_남긴다() {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH)).andRespond(withServerError());

		client.statusOf(ORDER_ID);

		assertThat(levels()).containsExactly(Level.WARN);
	}

	@Test
	@DisplayName("요청 한도 초과(4095)는 WARN 으로 남긴다")
	void 요청_한도_초과는_WARN_으로_남긴다() {
		respond("""
			{"resultType":"FAIL","error":{"errorCode":4095,"reason":"too many requests"}}
			""");

		client.statusOf(ORDER_ID);

		assertThat(levels()).containsExactly(Level.WARN);
	}

	@Test
	@DisplayName("한도 초과가 아닌 업무 실패 응답은 ERROR 로 남긴다")
	void 업무_실패_응답은_ERROR_로_남긴다() {
		respond("""
			{"resultType":"FAIL","error":{"errorCode":"4000","reason":"invalid"}}
			""");

		client.statusOf(ORDER_ID);

		assertThat(levels()).containsExactly(Level.ERROR);
	}

	@Test
	@Verification("payment-036")
	@DisplayName("조회 실패 로그에는 주문 식별자 원문 대신 앞 4자만 남긴다")
	void 실패_로그에는_원문이_없다() {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH)).andRespond(withServerError());

		client.statusOf(ORDER_ID);

		assertThat(messages()).noneMatch(message -> message.contains(ORDER_ID))
			.anyMatch(message -> message.contains("13c9***"));
	}

	private void respond(String body) {
		server.expect(requestTo(BASE_URL + ORDER_STATUS_PATH))
			.andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
	}

	private List<Level> levels() {
		return logs.list.stream().map(ILoggingEvent::getLevel).toList();
	}

	private List<String> messages() {
		return logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
	}

	private static Logger clientLogger() {
		return (Logger) LoggerFactory.getLogger(TossOrderClient.class);
	}
}
