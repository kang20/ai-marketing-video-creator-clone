package kang20.ytcreator.model.subscription;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SubscriptionHistoryValuesTest {

	@Test
	@DisplayName("구독 이력의 출처는 웹훅 · 재확인 둘이다")
	void 출처는_둘이다() {
		SubscriptionHistorySource[] sources = SubscriptionHistorySource.values();

		assertThat(sources).extracting(Enum::name).containsExactly("WEBHOOK", "RECHECK");
	}

	@Test
	@Verification("subscription-024")
	@DisplayName("구독 이력의 처리 결과는 반영 · 순서로 무시 · 모르는 주문 셋이다")
	void 처리_결과는_셋이다() {
		SubscriptionHistoryResult[] results = SubscriptionHistoryResult.values();

		assertThat(results).extracting(Enum::name).containsExactly("APPLIED", "OUTDATED", "UNKNOWN_ORDER");
	}
}
