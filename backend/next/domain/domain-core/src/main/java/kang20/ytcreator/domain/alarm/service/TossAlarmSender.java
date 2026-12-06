package kang20.ytcreator.domain.alarm.service;

import static kang20.ytcreator.domain.alarm.config.AlarmClientConfig.ALARM_REST_CLIENT;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Map;
import kang20.ytcreator.domain.alarm.config.AlarmProperties;
import kang20.ytcreator.domain.alarm.model.SendResult;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

@Component
public class TossAlarmSender {

	static final String SEND_PATH = "/api-partner/v1/apps-in-toss/messenger/send-message";

	static final String HEADER_ANON_KEY = "x-anon-key";

	static final String DISABLED = "알림 발송이 꺼져 있다";

	static final String NO_TEMPLATE_CODE = "발송 코드가 없다";

	static final String TIMEOUT = "시간 초과";

	static final String SERVER_ERROR = "서버 오류";

	static final String CALL_FAILED = "호출 실패";

	private static final String RESULT_SUCCESS = "SUCCESS";

	private static final String MASK = "***";

	private final RestClient restClient;
	private final AlarmProperties properties;

	@Autowired
	TossAlarmSender(@Qualifier(ALARM_REST_CLIENT) ObjectProvider<RestClient> restClient, AlarmProperties properties) {
		this(restClient.getIfAvailable(), properties);
	}

	TossAlarmSender(RestClient restClient, AlarmProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	public SendResult send(String anonymousKey, JobNotice notice) {
		if (restClient == null) {
			return SendResult.unsent(DISABLED);
		}
		return properties.templateCodeOf(notice.key())
			.map(templateCode -> call(anonymousKey, templateCode, notice.variables()))
			.orElseGet(() -> SendResult.unsent(NO_TEMPLATE_CODE + " — " + notice.key()));
	}

	private SendResult call(String anonymousKey, String templateCode, Map<String, String> variables) {
		try {
			SendResponse response = restClient.post()
				.uri(SEND_PATH)
				.header(HEADER_ANON_KEY, anonymousKey)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new SendRequest(templateCode, variables))
				.retrieve()
				.body(SendResponse.class);

			if (accepted(response)) {
				return SendResult.accepted(templateCode);
			}
			return SendResult.rejected(templateCode, masked(reasonOf(response), anonymousKey));
		} catch (HttpServerErrorException e) {
			return SendResult.rejected(templateCode, SERVER_ERROR + " — HTTP " + e.getStatusCode().value());
		} catch (RuntimeException e) {
			return SendResult.rejected(templateCode, masked(failureOf(e), anonymousKey));
		}
	}

	private static boolean accepted(SendResponse response) {
		return response != null && RESULT_SUCCESS.equals(response.resultType());
	}

	private static String reasonOf(SendResponse response) {
		if (response == null) {
			return "응답 본문이 비었다";
		}
		if (response.error() == null) {
			return "접수되지 않았다: " + response.resultType();
		}
		return response.error().errorCode() + " " + response.error().reason();
	}

	private static String failureOf(RuntimeException e) {
		if (timedOut(e)) {
			return TIMEOUT;
		}
		return CALL_FAILED + " — " + e.getClass().getSimpleName() + ": " + e.getMessage();
	}

	private static boolean timedOut(Throwable e) {
		for (Throwable cause = e; cause != null; cause = cause.getCause()) {
			if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) {
				return true;
			}
		}
		return false;
	}

	private static String masked(String reason, String anonymousKey) {
		return reason.replace(anonymousKey, MASK);
	}

	record SendRequest(String templateSetCode, Map<String, String> context) {
	}

	record SendResponse(String resultType, SendError error) {
	}

	record SendError(String errorCode, String reason) {
	}
}
