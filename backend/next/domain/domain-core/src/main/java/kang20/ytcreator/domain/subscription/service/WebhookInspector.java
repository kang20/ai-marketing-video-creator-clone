package kang20.ytcreator.domain.subscription.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 토스 구독 웹훅을 반영해도 되는지 판정한다.
 * <p>
 * 판정 순서는 진위 → 등록 검증 이벤트 → 본문 형식이다.
 * 진위를 가장 먼저 보므로 위조 요청은 본문이 깨져 있어도 형식 오류가 아니라 인증 실패로 끝난다.
 */
@Component
public class WebhookInspector {

	private static final List<String> ACCEPTED_PREFIXES = List.of("Basic ", "Bearer ");

	// 콘솔에 등록한 값 그대로. 설정이 비어 있으면 null 이고, 그때는 모든 웹훅을 거부한다.
	private final byte[] expectedSecret;

	public WebhookInspector(@Value("${subscription.webhook.secret:}") String secret) {
		this.expectedSecret = StringUtils.hasText(secret) ? secret.getBytes(StandardCharsets.UTF_8) : null;
	}

	/**
	 * @return 구독 상태에 반영할 웹훅이면 true, 콜백 URL 등록 검증 이벤트면 false
	 * @throws CoreException 헤더가 없거나 다르면 INVALID_TOKEN(AUTH_002),
	 *                       상태 변경 웹훅인데 주문 식별자나 변경 후 상태가 없으면 INVALID_REQUEST(COMMON_001)
	 */
	public boolean shouldApply(String authorization, SubscriptionWebhook webhook) {
		if (!isAuthentic(authorization)) {
			throw new CoreException(ErrorType.INVALID_TOKEN);
		}
		// 콘솔이 콜백 URL 을 등록할 때 보내는 확인용 이벤트. 수신 성공만 돌려주고 아무것도 반영하지 않는다.
		if (webhook.isRegistrationVerification()) {
			return false;
		}
		if (webhook.orderId() == null || webhook.current() == null) {
			throw new CoreException(ErrorType.INVALID_REQUEST);
		}
		return true;
	}

	// 토스 웹훅에는 서명이 없어 Authorization 헤더 값이 진위를 확인하는 유일한 수단이다.
	private boolean isAuthentic(String authorization) {
		if (expectedSecret == null || authorization == null) {
			return false;
		}
		return ACCEPTED_PREFIXES.stream()
			.filter(authorization::startsWith)
			.findFirst()
			.map(prefix -> authorization.substring(prefix.length()).getBytes(StandardCharsets.UTF_8))
			// equals 는 처음 다른 바이트에서 멈춰 응답 시간으로 시크릿을 한 글자씩 추측당할 수 있다. 상수 시간 비교를 쓴다.
			.map(presented -> MessageDigest.isEqual(expectedSecret, presented))
			.orElse(false);
	}
}
