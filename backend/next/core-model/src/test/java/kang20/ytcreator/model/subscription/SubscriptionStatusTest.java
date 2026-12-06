package kang20.ytcreator.model.subscription;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Optional;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SubscriptionStatusTest {

	@Test
	@Verification({"subscription-032", "subscription-033"})
	@DisplayName("SubscriptionStatus.from — 6종은 복원되고 모르는 값은 비어서 돌아온다")
	void 여섯_종은_복원되고_모르는_값은_비어_있다() {
		Optional<SubscriptionStatus> unknown = SubscriptionStatus.from("TOSS_INVENTED_THIS");

		assertThat(Arrays.stream(SubscriptionStatus.values()).map(status -> SubscriptionStatus.from(status.name())))
			.containsExactly(
				Optional.of(SubscriptionStatus.ACTIVE), Optional.of(SubscriptionStatus.IN_GRACE_PERIOD),
				Optional.of(SubscriptionStatus.ON_HOLD), Optional.of(SubscriptionStatus.PAUSED),
				Optional.of(SubscriptionStatus.EXPIRED), Optional.of(SubscriptionStatus.REVOKED));
		assertThat(unknown).isEmpty();
	}

	@Test
	@Verification("subscription-032")
	@DisplayName("구독 상태는 토스의 어휘 그대로 여섯이다")
	void 구독_상태는_여섯이다() {
		SubscriptionStatus[] statuses = SubscriptionStatus.values();

		assertThat(statuses).extracting(Enum::name)
			.containsExactly("ACTIVE", "IN_GRACE_PERIOD", "ON_HOLD", "PAUSED", "EXPIRED", "REVOKED");
	}

	@Test
	@Verification("subscription-033")
	@DisplayName("비어 온 상태 값은 비어서 돌아온다")
	void 비어_온_값은_비어_있다() {
		Optional<SubscriptionStatus> empty = SubscriptionStatus.from(null);

		assertThat(empty).isEmpty();
	}

	@Test
	@Verification("subscription-033")
	@DisplayName("대소문자가 다른 상태 값은 모르는 값이다")
	void 대소문자가_다르면_모르는_값이다() {
		Optional<SubscriptionStatus> lowerCase = SubscriptionStatus.from("active");

		assertThat(lowerCase).isEmpty();
	}
}
