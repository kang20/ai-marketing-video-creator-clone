package kang20.ytcreator.domain.payment.service;

import static kang20.ytcreator.domain.payment.config.TossClientConfig.TOSS_REST_CLIENT;

import kang20.ytcreator.domain.payment.model.TossOrderStatus;
import kang20.ytcreator.model.payment.OrderIdFormat;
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
public class TossOrderClient {
	static final String ORDER_STATUS_PATH = "/api-partner/v1/apps-in-toss/order/get-order-status";

	private final RestClient restClient;

	@Autowired
	TossOrderClient(@Qualifier(TOSS_REST_CLIENT) ObjectProvider<RestClient> restClient) {
		this(restClient.getIfAvailable());
	}

	TossOrderClient(RestClient restClient) {
		this.restClient = restClient;
	}

	public TossOrderStatus statusOf(String orderId) {
		if (restClient == null) {
			log.warn("[toss] 연동 꺼짐 — 주문 조회 불가");
			return TossOrderStatus.unavailable();
		}
		try {
			return read(request(orderId), orderId);
		} catch (HttpClientErrorException rejected) {
			log.error("[toss] 토스가 요청을 거절했다 — 인증서·미니앱 설정을 확인하라. status={}, orderId={}",
				rejected.getStatusCode().value(), OrderIdFormat.mask(orderId));
			return TossOrderStatus.unavailable();
		} catch (RestClientException unreachable) {
			log.warn("[toss] 일시 장애로 조회 실패({}) — 복원이 다시 요청한다. orderId={}",
				unreachable.getClass().getSimpleName(), OrderIdFormat.mask(orderId));
			return TossOrderStatus.unavailable();
		}
	}

	private Envelope request(String orderId) {
		return restClient.post()
			.uri(ORDER_STATUS_PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.body(new OrderStatusRequest(orderId))
			.retrieve()
			.body(Envelope.class);
	}

	private static TossOrderStatus read(Envelope envelope, String orderId) {
		if (envelope == null) {
			log.warn("[toss] 응답 본문 없음 — orderId={}", OrderIdFormat.mask(orderId));
			return TossOrderStatus.unavailable();
		}
		if (envelope.isRateLimited()) {
			log.warn("[toss] 요청 한도 초과 — 복원이 다시 요청한다. orderId={}", OrderIdFormat.mask(orderId));
			return TossOrderStatus.unavailable();
		}
		if (!envelope.isSuccess()) {
			log.error("[toss] 업무 실패 응답 — errorCode={}, orderId={}", envelope.errorCode(), OrderIdFormat.mask(orderId));
			return TossOrderStatus.unavailable();
		}
		return TossOrderStatus.of(envelope.success().status(), envelope.success().sku());
	}

	record OrderStatusRequest(String orderId) {
	}

	record Envelope(String resultType, Success success, Error error) {

		private static final String RESULT_SUCCESS = "SUCCESS";

		private static final String RATE_LIMITED = "4095";

		boolean isSuccess() {
			return RESULT_SUCCESS.equals(resultType) && success != null;
		}

		boolean isRateLimited() {
			return RATE_LIMITED.equals(errorCode());
		}

		String errorCode() {
			return error == null ? null : error.errorCode();
		}

		record Success(String orderId, String status, String reason, String sku, String statusDeterminedAt) {
		}

		record Error(String errorCode, String reason) {
		}
	}
}
