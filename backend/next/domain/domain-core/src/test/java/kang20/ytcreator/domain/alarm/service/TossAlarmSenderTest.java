package kang20.ytcreator.domain.alarm.service;

import static kang20.ytcreator.domain.alarm.service.TossAlarmSender.HEADER_ANON_KEY;
import static kang20.ytcreator.domain.alarm.service.TossAlarmSender.SEND_PATH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Map;
import kang20.ytcreator.domain.alarm.AlarmFixture;
import kang20.ytcreator.domain.alarm.config.AlarmProperties;
import kang20.ytcreator.domain.alarm.model.SendResult;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TossAlarmSenderTest {

	private static final String BASE_URL = "https://toss.test";

	private static final String SEND_URL = BASE_URL + SEND_PATH;

	private static final String ANON_KEY = "anon-key-원문";

	private static final String SCRIPT_CODE = "ytc-script-ready";

	private static final String VIDEO_CODE = "ytc-video-ready";

	private static final AlarmProperties PROPERTIES = new AlarmProperties(BASE_URL,
		Map.of(Notice.SCRIPT_READY, SCRIPT_CODE, Notice.VIDEO_READY, VIDEO_CODE), null);

	private static final String SUCCESS = """
		{"resultType":"SUCCESS","success":{"msgCount":1,"sentPushCount":1,"sentInboxCount":0,
		"detail":{"sentPush":[{"contentId":"c-1"}]},"fail":{"sentPush":[]}}}
		""";

	private MockRestServiceServer server;

	private TossAlarmSender sender;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
		server = MockRestServiceServer.bindTo(builder).build();
		sender = new TossAlarmSender(builder.build(), PROPERTIES);
	}

	@Test
	@Verification("alarm-008")
	@DisplayName("익명키는 x-anon-key 헤더로, 템플릿 코드는 본문으로 보낸다")
	void 익명키_헤더와_템플릿_코드를_보낸다() {
		server.expect(requestTo(SEND_URL))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header(HEADER_ANON_KEY, ANON_KEY))
			.andExpect(jsonPath("$.templateSetCode").value(SCRIPT_CODE))
			.andRespond(withSuccess(SUCCESS, MediaType.APPLICATION_JSON));

		sender.send(ANON_KEY, AlarmFixture.SCRIPT_READY);

		server.verify();
	}

	@Test
	@Verification("alarm-009")
	@DisplayName("처리 결과가 SUCCESS 이면 접수다")
	void 성공_응답이면_접수다() {
		server.expect(requestTo(SEND_URL)).andRespond(withSuccess(SUCCESS, MediaType.APPLICATION_JSON));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.SCRIPT_READY);

		assertThat(result).isEqualTo(SendResult.accepted(SCRIPT_CODE));
	}

	@Test
	@Verification("alarm-036")
	@DisplayName("사건의 템플릿 변수를 본문에 그대로 싣는다")
	void 템플릿_변수를_본문에_싣는다() {
		server.expect(requestTo(SEND_URL))
			.andExpect(jsonPath("$.context.title").value("여행 브이로그"))
			.andRespond(withSuccess(SUCCESS, MediaType.APPLICATION_JSON));

		sender.send(ANON_KEY, new JobNotice(Notice.SCRIPT_READY, Map.of("title", "여행 브이로그")));

		server.verify();
	}

	@Test
	@Verification("alarm-037")
	@DisplayName("템플릿 변수가 없는 사건은 빈 템플릿 변수로 보낸다")
	void 변수가_없으면_빈_템플릿_변수로_보낸다() {
		server.expect(requestTo(SEND_URL))
			.andExpect(jsonPath("$.context").isMap())
			.andExpect(jsonPath("$.context").isEmpty())
			.andRespond(withSuccess(SUCCESS, MediaType.APPLICATION_JSON));

		sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		server.verify();
	}

	@Test
	@Verification("alarm-010")
	@DisplayName("비즈니스 오류는 HTTP 200 으로 온다 — resultType 이 SUCCESS 가 아니면 실패다")
	void 성공_응답이라도_resultType_이_아니면_실패다() {
		server.expect(requestTo(SEND_URL)).andRespond(withSuccess(
			"{\"resultType\":\"FAIL\",\"error\":{\"errorCode\":\"5004\",\"reason\":\"승인되지 않은 템플릿\"}}",
			MediaType.APPLICATION_JSON));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result).isEqualTo(SendResult.rejected(VIDEO_CODE, "5004 승인되지 않은 템플릿"));
	}

	@Test
	@Verification("alarm-011")
	@DisplayName("실패 응답에 error 가 없으면 resultType 만으로 사유를 남긴다")
	void error_가_없으면_resultType_을_사유로_남긴다() {
		server.expect(requestTo(SEND_URL))
			.andRespond(withSuccess("{\"resultType\":\"HTTP_TIMEOUT\"}", MediaType.APPLICATION_JSON));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result.failureReason()).contains("HTTP_TIMEOUT");
	}

	@Test
	@Verification("alarm-012")
	@DisplayName("본문이 비면 접수로 보지 않는다")
	void 본문이_비면_실패다() {
		server.expect(requestTo(SEND_URL)).andRespond(withSuccess("", MediaType.APPLICATION_JSON));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.SCRIPT_READY);

		assertThat(result).isEqualTo(SendResult.rejected(SCRIPT_CODE, "응답 본문이 비었다"));
	}

	@Test
	@Verification({"alarm-016", "alarm-032"})
	@DisplayName("발송 코드가 없으면 외부를 부르지 않는다 — 검수가 끝나지 않았다는 뜻이다")
	void 발송_코드가_없으면_부르지_않는다() {
		SendResult result = sender.send(ANON_KEY, AlarmFixture.JOB_FAILED);

		assertThat(result).isEqualTo(SendResult.unsent(TossAlarmSender.NO_TEMPLATE_CODE + " — JOB_FAILED"));
		server.verify();
	}

	@Test
	@Verification({"alarm-015", "alarm-032"})
	@DisplayName("외부를 부르지 않고 거부한다 — 없는 설정으로 부르면 실패가 네트워크 오류로 위장된다")
	void 꺼져_있으면_부르지_않고_거부한다() {
		TossAlarmSender disabled = new TossAlarmSender(noRestClient(), PROPERTIES);

		SendResult result = disabled.send(ANON_KEY, AlarmFixture.SCRIPT_READY);

		assertThat(result).isEqualTo(SendResult.unsent(TossAlarmSender.DISABLED));
	}

	@Test
	@Verification("alarm-013")
	@DisplayName("호출이 터져도 예외를 밖으로 던지지 않는다 — 던지면 보조 채널이 본류를 멈춘다")
	void 예외를_밖으로_던지지_않는다() {
		server.expect(requestTo(SEND_URL)).andRespond(withException(new IOException("연결이 끊겼다")));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result.failureReason()).startsWith(TossAlarmSender.CALL_FAILED);
	}

	@Test
	@Verification("alarm-013")
	@DisplayName("토스가 요청을 거절해도 접수 안 됨과 사유로 끝낸다")
	void 요청_거절도_사유로_끝낸다() {
		server.expect(requestTo(SEND_URL)).andRespond(withBadRequest());

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result.failureReason()).startsWith(TossAlarmSender.CALL_FAILED);
	}

	@Test
	@Verification("alarm-029")
	@DisplayName("응답 상한을 넘기면 접수 안 됨과 시간 초과 사유를 남기고 다시 부르지 않는다")
	void 응답_상한을_넘기면_시간_초과다() {
		server.expect(once(), requestTo(SEND_URL))
			.andRespond(withException(new SocketTimeoutException("Read timed out")));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.SCRIPT_READY);

		assertThat(result).isEqualTo(SendResult.rejected(SCRIPT_CODE, TossAlarmSender.TIMEOUT));
		server.verify();
	}

	@Test
	@Verification("alarm-029")
	@DisplayName("HTTP 클라이언트의 시간 초과도 시간 초과 사유로 남긴다")
	void HTTP_클라이언트_시간_초과도_시간_초과다() {
		server.expect(requestTo(SEND_URL)).andRespond(withException(new HttpTimeoutException("request timed out")));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.SCRIPT_READY);

		assertThat(result.failureReason()).isEqualTo(TossAlarmSender.TIMEOUT);
	}

	@Test
	@Verification("alarm-030")
	@DisplayName("토스가 서버 오류로 답하면 접수 안 됨과 서버 오류 사유를 남기고 다시 부르지 않는다")
	void 서버_오류면_서버_오류_사유다() {
		server.expect(once(), requestTo(SEND_URL)).andRespond(withServerError());

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result)
			.isEqualTo(SendResult.rejected(VIDEO_CODE, TossAlarmSender.SERVER_ERROR + " — HTTP 500"));
		server.verify();
	}

	@Test
	@Verification("alarm-031")
	@DisplayName("토스를 부른 발송은 접수되지 않아도 실어 보낸 발송 코드를 돌려준다")
	void 부른_발송은_발송_코드를_돌려준다() {
		server.expect(requestTo(SEND_URL)).andRespond(withServerError());

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result.templateCode()).isEqualTo(VIDEO_CODE);
	}

	@Test
	@Verification("alarm-025")
	@DisplayName("실패 사유에 익명키 원문이 실리지 않는다")
	void 실패_사유에_익명키가_없다() {
		server.expect(requestTo(SEND_URL)).andRespond(withSuccess(
			"{\"resultType\":\"FAIL\",\"error\":{\"errorCode\":\"4010\",\"reason\":\"인증 정보 없음: " + ANON_KEY + "\"}}",
			MediaType.APPLICATION_JSON));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result.failureReason()).startsWith("4010").doesNotContain(ANON_KEY);
	}

	@Test
	@Verification("alarm-025")
	@DisplayName("호출 실패 사유에도 익명키 원문이 실리지 않는다")
	void 호출_실패_사유에도_익명키가_없다() {
		server.expect(requestTo(SEND_URL)).andRespond(withException(new IOException("거절된 키 " + ANON_KEY)));

		SendResult result = sender.send(ANON_KEY, AlarmFixture.VIDEO_READY);

		assertThat(result.failureReason()).doesNotContain(ANON_KEY);
	}

	private static ObjectProvider<RestClient> noRestClient() {
		ObjectProvider<RestClient> provider = mock();
		when(provider.getIfAvailable()).thenReturn(null);
		return provider;
	}
}
