package kang20.ytcreator.storage.db.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SubscriptionHistoryEntityTest {

	private static final String ORDER_ID = "13c9a1ff-6f0e-4a2b-9f10-5c7a1e2d3b4c";

	private static final Long USER_ID = 42L;

	private static final LocalDateTime OCCURRED_AT = LocalDateTime.of(2026, 9, 1, 0, 0);

	private static final SubscriptionSnapshot BEFORE =
		new SubscriptionSnapshot("ACTIVE", LocalDateTime.of(2026, 9, 6, 0, 0), true);

	private static final SubscriptionSnapshot AFTER =
		new SubscriptionSnapshot("EXPIRED", LocalDateTime.of(2026, 10, 6, 0, 0), false);

	@Test
	@Verification("subscription-023")
	@DisplayName("웹훅 이력은 주문 식별자 · 변경 사유 · 발생 시각 · 변경 전후 상태 · 처리 결과로 만든다")
	void 웹훅_이력을_만든다() {
		SubscriptionHistoryEntity history = SubscriptionHistoryEntity.webhook(ORDER_ID, "RENEWED", OCCURRED_AT,
			BEFORE, AFTER, SubscriptionHistoryResult.OUTDATED);

		assertThat(history)
			.extracting(SubscriptionHistoryEntity::getSource, SubscriptionHistoryEntity::getOrderId,
				SubscriptionHistoryEntity::getUserId, SubscriptionHistoryEntity::getChangeReason,
				SubscriptionHistoryEntity::getOccurredAt, SubscriptionHistoryEntity::getBefore,
				SubscriptionHistoryEntity::getAfter, SubscriptionHistoryEntity::getResult)
			.containsExactly(SubscriptionHistorySource.WEBHOOK, ORDER_ID, null, "RENEWED", OCCURRED_AT, BEFORE,
				AFTER, SubscriptionHistoryResult.OUTDATED);
	}

	@Test
	@Verification("subscription-026")
	@DisplayName("웹훅 이력은 변경 사유 · 발생 시각 · 변경 전 상태가 비어도 만든다")
	void 웹훅_이력은_빈_값을_그대로_둔다() {
		SubscriptionHistoryEntity history = SubscriptionHistoryEntity.webhook(ORDER_ID, null, null, null, AFTER,
			SubscriptionHistoryResult.APPLIED);

		assertThat(history)
			.extracting(SubscriptionHistoryEntity::getChangeReason, SubscriptionHistoryEntity::getOccurredAt,
				SubscriptionHistoryEntity::getBefore)
			.containsOnlyNulls();
	}

	@Test
	@Verification("subscription-028")
	@DisplayName("재확인 이력은 주문 식별자 · 사용자 · 보정 전후 상태로 만들고 처리 결과는 반영이다")
	void 재확인_이력을_만든다() {
		SubscriptionHistoryEntity history = SubscriptionHistoryEntity.recheck(ORDER_ID, USER_ID, BEFORE, AFTER);

		assertThat(history)
			.extracting(SubscriptionHistoryEntity::getSource, SubscriptionHistoryEntity::getOrderId,
				SubscriptionHistoryEntity::getUserId, SubscriptionHistoryEntity::getChangeReason,
				SubscriptionHistoryEntity::getOccurredAt, SubscriptionHistoryEntity::getBefore,
				SubscriptionHistoryEntity::getAfter, SubscriptionHistoryEntity::getResult)
			.containsExactly(SubscriptionHistorySource.RECHECK, ORDER_ID, USER_ID, null, null, BEFORE, AFTER,
				SubscriptionHistoryResult.APPLIED);
	}

	@Test
	@Verification("subscription-023")
	@DisplayName("주문 식별자 없이는 구독 이력을 만들 수 없다")
	void 주문_식별자는_필수다() {
		ThrowingCallable create = () -> SubscriptionHistoryEntity.webhook(null, "RENEWED", OCCURRED_AT, BEFORE,
			AFTER, SubscriptionHistoryResult.APPLIED);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("subscription-023")
	@DisplayName("변경 후 상태 없이는 구독 이력을 만들 수 없다")
	void 변경_후_상태는_필수다() {
		ThrowingCallable create = () -> SubscriptionHistoryEntity.webhook(ORDER_ID, "RENEWED", OCCURRED_AT, BEFORE,
			null, SubscriptionHistoryResult.APPLIED);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("subscription-023")
	@DisplayName("처리 결과 없이는 웹훅 이력을 만들 수 없다")
	void 처리_결과는_필수다() {
		ThrowingCallable create = () -> SubscriptionHistoryEntity.webhook(ORDER_ID, "RENEWED", OCCURRED_AT, BEFORE,
			AFTER, null);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("subscription-028")
	@DisplayName("사용자 없이는 재확인 이력을 만들 수 없다")
	void 재확인_이력의_사용자는_필수다() {
		ThrowingCallable create = () -> SubscriptionHistoryEntity.recheck(ORDER_ID, null, BEFORE, AFTER);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("subscription-028")
	@DisplayName("보정 전 상태 없이는 재확인 이력을 만들 수 없다")
	void 재확인_이력의_보정_전_상태는_필수다() {
		ThrowingCallable create = () -> SubscriptionHistoryEntity.recheck(ORDER_ID, USER_ID, null, AFTER);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("subscription-030")
	@DisplayName("구독 이력에는 상태를 바꾸는 공개 행위가 없다")
	void 상태를_바꾸는_공개_행위가_없다() {
		List<Method> declared = Arrays.asList(SubscriptionHistoryEntity.class.getDeclaredMethods());

		assertThat(declared)
			.filteredOn(method -> Modifier.isPublic(method.getModifiers()))
			.filteredOn(method -> !Modifier.isStatic(method.getModifiers()))
			.extracting(Method::getName)
			.allMatch(name -> name.startsWith("get"));
	}
}
