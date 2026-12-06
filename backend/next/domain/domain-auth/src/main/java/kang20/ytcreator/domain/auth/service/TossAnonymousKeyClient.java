package kang20.ytcreator.domain.auth.service;

import static kang20.ytcreator.domain.auth.config.AuthTossClientConfig.AUTH_TOSS_REST_CLIENT;

import kang20.ytcreator.domain.auth.model.ExchangeResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
public class TossAnonymousKeyClient {
	static final String EXCHANGE_PATH = "/api-partner/v1/apps-in-toss/users/anon-key/exchange";

	private final RestClient restClient;

	@Autowired
	TossAnonymousKeyClient(@Qualifier(AUTH_TOSS_REST_CLIENT) ObjectProvider<RestClient> restClient) {
		this(restClient.getIfAvailable());
	}

	TossAnonymousKeyClient(RestClient restClient) {
		this.restClient = restClient;
	}

	public ExchangeResult exchange(String code) {
		if (restClient == null) {
			log.warn("[auth] 토스 교환 연동 꺼짐 — 인증 코드 로그인 불가");
			return ExchangeResult.unavailable();
		}
		try {
			return read(request(code));
		} catch (HttpClientErrorException rejected) {
			log.error("[auth] 토스가 교환 요청을 거절했다 — 인증서·미니앱 설정을 확인하라. status={}",
				rejected.getStatusCode().value());
			return ExchangeResult.unavailable();
		} catch (RestClientException unreachable) {
			log.warn("[auth] 토스 교환 호출 실패({}) — 로그인 실패로 끝낸다",
				unreachable.getClass().getSimpleName());
			return ExchangeResult.unavailable();
		}
	}

	private Envelope request(String code) {
		return restClient.post()
			.uri(EXCHANGE_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.body(new ExchangeRequest(code))
			.retrieve()
			.body(Envelope.class);
	}

	private static ExchangeResult read(Envelope envelope) {
		if (envelope == null) {
			log.warn("[auth] 토스 교환 응답 본문 없음 — 로그인 실패로 끝낸다");
			return ExchangeResult.unavailable();
		}
		if (envelope.isSuccess()) {
			return ExchangeResult.exchanged(envelope.success().anonKey());
		}
		if (envelope.isInvalidCode()) {
			log.info("[auth] 토스가 인증 코드를 무효로 답했다");
			return ExchangeResult.invalidCode();
		}
		if (envelope.isRateLimited()) {
			log.warn("[auth] 토스 교환 한도 초과 — retryAfterSeconds={}", envelope.retryAfterSeconds());
			return ExchangeResult.rateLimited(envelope.retryAfterSeconds());
		}
		log.error("[auth] 토스 교환 실패 응답 — resultType={}, errorCode={}", envelope.resultType(), envelope.errorCode());
		return ExchangeResult.unavailable();
	}

	record ExchangeRequest(String code) {
	}

	record Envelope(String resultType, Success success, Error error) {

		private static final String RESULT_SUCCESS = "SUCCESS";

		private static final String RESULT_FAIL = "FAIL";

		private static final String INVALID_CODE = "4011";

		private static final String RATE_LIMITED = "4095";

		boolean isSuccess() {
			return RESULT_SUCCESS.equals(resultType) && success != null;
		}

		boolean isInvalidCode() {
			return RESULT_FAIL.equals(resultType) && INVALID_CODE.equals(errorCode());
		}

		boolean isRateLimited() {
			return RESULT_FAIL.equals(resultType) && RATE_LIMITED.equals(errorCode());
		}

		String errorCode() {
			return error == null ? null : error.errorCode();
		}

		Long retryAfterSeconds() {
			return error == null || error.data() == null ? null : error.data().retryAfterSeconds();
		}

		record Success(String anonKey) {
		}

		record Error(String errorCode, String reason, ErrorData data) {
		}

		record ErrorData(Long retryAfterSeconds) {
		}
	}
}
