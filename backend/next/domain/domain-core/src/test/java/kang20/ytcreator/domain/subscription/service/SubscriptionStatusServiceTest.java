package kang20.ytcreator.domain.subscription.service;

import static kang20.ytcreator.domain.subscription.SubscriptionFixture.AUTH_HEADER;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.SECRET;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.recheck;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.snapshot;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.statusChanged;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.ACTIVE;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.EXPIRED;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.IN_GRACE_PERIOD;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.ON_HOLD;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.PAUSED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.domain.subscription.SubscriptionFixture;
import kang20.ytcreator.domain.subscription.model.SubscriptionRecheck;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionSnapshot;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;

class SubscriptionStatusServiceTest extends SubscriptionServiceTestSupport {

	@Test
	@Verification("subscription-007")
	@DisplayName("등록한 값이 Basic 스킴으로 오면 통과한다")
	void 시크릿이_맞으면_통과한다() {
		subscriptionService.grant(user.userId(), order);

		subscriptionStatusService.handleWebhook(AUTH_HEADER, statusChanged(order, FIRST, null,
			snapshot(ACTIVE, LATER_EXPIRY, true)));

		assertThat(rowOf(order).getLastWebhookOccurredAt()).isEqualTo(FIRST);
	}

	@Test
	@Verification("subscription-008")
	@DisplayName("S12 — 시크릿이 다르면 AUTH_002 로 거부하고 아무것도 반영하지 않는다")
	void 시크릿이_다르면_거부하고_반영하지_않는다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook webhook = statusChanged(order, FIRST, null, snapshot(EXPIRED, null, false));

		failQuietly(() -> subscriptionStatusService.handleWebhook("Basic wrong-secret", webhook));

		assertThat(rowOf(order).getSubscriptionStatus()).isEqualTo(ACTIVE);
	}

	@Test
	@Verification("subscription-008")
	@DisplayName("시크릿이 다른 웹훅은 AUTH_002 로 실패한다")
	void 시크릿이_다르면_AUTH_002_다() {
		SubscriptionWebhook webhook = statusChanged(order, FIRST, null, snapshot(EXPIRED, null, false));

		ThrowingCallable forged = () -> subscriptionStatusService.handleWebhook("Basic wrong-secret", webhook);

		assertRejected(forged, ErrorType.INVALID_TOKEN);
	}

	@ParameterizedTest(name = "[{0}] 는 거부")
	@ValueSource(strings = {"Basic forged", "Basic " + SECRET + "x", "Basic TEST-WEBHOOK-SHARED-SECRET", "Basic "})
	@Verification("subscription-008")
	@DisplayName("값이 다르면 AUTH_002 다 — 접두사만 같아도 거부다")
	void 값이_다르면_거부한다(String authorization) {
		SubscriptionWebhook webhook = statusChanged(order, FIRST, null, snapshot(ACTIVE, null, true));

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(authorization, webhook);

		assertRejected(receive, ErrorType.INVALID_TOKEN);
	}

	@ParameterizedTest(name = "[{0}] 는 거부")
	@ValueSource(strings = {SECRET, "Token " + SECRET, "basic " + SECRET, "bearer " + SECRET})
	@Verification("subscription-008")
	@DisplayName("Basic 스킴이 없으면 AUTH_002 다 — 값만 온 헤더도, 다른 스킴도")
	void 스킴이_없으면_거부한다(String authorization) {
		SubscriptionWebhook webhook = statusChanged(order, FIRST, null, snapshot(ACTIVE, null, true));

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(authorization, webhook);

		assertRejected(receive, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("subscription-008")
	@DisplayName("S12 — 시크릿이 없으면 AUTH_002 로 거부한다 — 형식 오류가 아니라 인증 실패다")
	void 시크릿이_없으면_AUTH_002_다() {
		SubscriptionWebhook webhook = statusChanged(order, FIRST, null, snapshot(ACTIVE, null, true));

		ThrowingCallable missing = () -> subscriptionStatusService.handleWebhook(null, webhook);

		assertRejected(missing, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("subscription-008")
	@DisplayName("헤더가 없으면(null) 400 이 아니라 AUTH_002 다")
	void 헤더가_없으면_거부한다() {
		SubscriptionWebhook broken = statusChanged(null, FIRST, null, null);

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(null, broken);

		assertRejected(receive, ErrorType.INVALID_TOKEN);
	}

	@ParameterizedTest(name = "설정값이 [{0}] 이면 무엇이 와도 거부")
	@ValueSource(strings = {"", "   "})
	@Verification("subscription-009")
	@DisplayName("시크릿 설정이 비어 있으면 항상 거부한다 — 열린 채로 뜨지 않는다")
	void 설정이_비면_항상_거부한다(String blank) {
		WebhookInspector closed = new WebhookInspector(blank);

		ThrowingCallable inspect = () -> closed.shouldApply("Basic " + blank,
			statusChanged(order, FIRST, null, snapshot(ACTIVE, null, true)));

		assertRejected(inspect, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("subscription-009")
	@DisplayName("시크릿 설정이 비어 있으면 헤더가 없어도 거부한다")
	void 설정이_비면_헤더가_없어도_거부한다() {
		WebhookInspector closed = new WebhookInspector("");

		ThrowingCallable inspect = () -> closed.shouldApply(null,
			statusChanged(order, FIRST, null, snapshot(ACTIVE, null, true)));

		assertRejected(inspect, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("subscription-010")
	@DisplayName("망가진 페이로드라도 시크릿이 틀리면 COMMON_001 이 아니라 AUTH_002 다")
	void 진위가_형식보다_먼저다() {
		SubscriptionWebhook broken = statusChanged(null, null, null, null);

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook("Basic forged", broken);

		assertRejected(receive, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("subscription-060")
	@DisplayName("등록한 값이 Bearer 스킴으로 와도 통과한다")
	void Bearer_스킴으로_와도_통과한다() {
		subscriptionService.grant(user.userId(), order);

		subscriptionStatusService.handleWebhook("Bearer " + SECRET, statusChanged(order, FIRST, null,
			snapshot(ACTIVE, LATER_EXPIRY, true)));

		assertThat(rowOf(order).getLastWebhookOccurredAt()).isEqualTo(FIRST);
	}

	@Test
	@Verification("subscription-060")
	@DisplayName("등록 검증 이벤트가 Bearer 스킴으로 와도 수신 성공이다")
	void Bearer_스킴의_등록_검증_이벤트는_성공한다() {
		SubscriptionWebhook registration = new SubscriptionWebhook(SubscriptionWebhook.REGISTRATION_VERIFICATION,
			null, null, null, null, null);

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook("Bearer " + SECRET, registration);

		assertThatCode(receive).doesNotThrowAnyException();
	}

	@Test
	@Verification("subscription-011")
	@DisplayName("S12 — 등록 검증 이벤트(orderId 없음)는 본문 처리 없이 수신 성공이다")
	void 등록_검증_이벤트는_성공한다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook registration = new SubscriptionWebhook(SubscriptionWebhook.REGISTRATION_VERIFICATION,
			null, null, null, null, null);

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(AUTH_HEADER, registration);

		assertThatCode(receive).doesNotThrowAnyException();
		assertThat(rowOf(order).getSubscriptionStatus()).isEqualTo(ACTIVE);
	}

	@Test
	@Verification("subscription-011")
	@DisplayName("등록 검증 이벤트는 본문이 비어 있어도 예외 없이 false 다 — 본문 처리 없음")
	void 등록_검증_이벤트는_처리하지_않는다() {
		SubscriptionWebhook registration = new SubscriptionWebhook(SubscriptionWebhook.REGISTRATION_VERIFICATION,
			null, null, null, null, null);

		receive(registration);

		assertThat(subscriptionRepository.count()).isZero();
		assertThat(subscriptionHistoryRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-012")
	@DisplayName("S12 — orderId 없는 상태 변경 웹훅은 COMMON_001 이다")
	void 주문_식별자가_없으면_COMMON_001_이다() {
		SubscriptionWebhook noOrderId = statusChanged(null, FIRST, null, snapshot(ACTIVE, null, true));

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(AUTH_HEADER, noOrderId);

		assertRejected(receive, ErrorType.INVALID_REQUEST);
	}

	@Test
	@Verification("subscription-012")
	@DisplayName("orderId·subscription·current 중 하나라도 없으면 COMMON_001 이다")
	void 주문_식별자가_없으면_형식_오류다() {
		SubscriptionWebhook noOrderId = statusChanged(null, FIRST, null, null);

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(AUTH_HEADER, noOrderId);

		assertRejected(receive, ErrorType.INVALID_REQUEST);
	}

	@Test
	@Verification("subscription-012")
	@DisplayName("S12 — 스냅샷이 통째로 빠진 페이로드는 500 이 아니라 COMMON_001 이다")
	void 스냅샷이_없으면_COMMON_001_이다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook broken = statusChanged(order, FIRST, null, null);

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(AUTH_HEADER, broken);

		assertRejected(receive, ErrorType.INVALID_REQUEST);
	}

	@Test
	@Verification("subscription-012")
	@DisplayName("변경 후 상태가 없는 상태 변경 웹훅은 COMMON_001 이다")
	void 변경_후_상태가_없으면_형식_오류다() {
		SubscriptionWebhook noStatus = statusChanged(order, FIRST, null, null);

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(AUTH_HEADER, noStatus);

		assertRejected(receive, ErrorType.INVALID_REQUEST);
	}

	@Test
	@Verification("subscription-013")
	@DisplayName("S12 — 모르는 상태 어휘의 웹훅은 COMMON_001 이고 아무것도 반영되지 않는다")
	void 모르는_상태_어휘는_COMMON_001_이다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook unknown = statusChanged(order, FIRST, null,
			new SubscriptionWebhook.Snapshot("TOSS_INVENTED_THIS", null, true));

		ThrowingCallable receive = () -> subscriptionStatusService.handleWebhook(AUTH_HEADER, unknown);

		assertRejected(receive, ErrorType.INVALID_REQUEST);
	}

	@Test
	@Verification("subscription-013")
	@DisplayName("모르는 상태 어휘의 웹훅은 구독을 바꾸지 않는다")
	void 모르는_상태_어휘는_반영하지_않는다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook unknown = statusChanged(order, FIRST, null,
			new SubscriptionWebhook.Snapshot("TOSS_INVENTED_THIS", null, true));

		failQuietly(() -> subscriptionStatusService.handleWebhook(AUTH_HEADER, unknown));

		assertThat(rowOf(order).getLastWebhookOccurredAt()).isNull();
	}

	@Test
	@Verification("subscription-014")
	@DisplayName("더 나중 웹훅은 변경 후 상태 · 만료 시각 · 자동 갱신 여부를 반영한다")
	void 나중_웹훅은_반영한다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(IN_GRACE_PERIOD, LATER_EXPIRY, true)));
		LocalDateTime later = FIRST.plusSeconds(1);

		receive(statusChanged(order, later, null, snapshot(ACTIVE, LATER_EXPIRY.plusMonths(1), false)));

		assertThat(rowOf(order))
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::isAutoRenew, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(ACTIVE, LATER_EXPIRY.plusMonths(1), false, later);
	}

	@Test
	@Verification("subscription-016")
	@DisplayName("S7 — 더 나중 웹훅만 반영된다. 과거·동일 시각 웹훅은 무시이고 오류가 아니다")
	void 과거_웹훅은_무시한다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(IN_GRACE_PERIOD, LATER_EXPIRY, true)));

		ThrowingCallable past = () -> receive(statusChanged(order, FIRST.minusDays(1), null,
			snapshot(EXPIRED, LocalDateTime.of(2025, 1, 1, 0, 0), false)));

		assertThatCode(past).doesNotThrowAnyException();
		assertRow(IN_GRACE_PERIOD, LATER_EXPIRY, FIRST);
	}

	@Test
	@Verification("subscription-016")
	@DisplayName("같은 발생 시각으로 다시 온 웹훅은 반영하지 않는다")
	void 같은_시각의_웹훅은_무시한다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(IN_GRACE_PERIOD, LATER_EXPIRY, true)));

		receive(statusChanged(order, FIRST, null, snapshot(PAUSED, LocalDateTime.of(2025, 1, 1, 0, 0), false)));

		assertRow(IN_GRACE_PERIOD, LATER_EXPIRY, FIRST);
	}

	@Test
	@Verification("subscription-017")
	@DisplayName("S9 — expiresAt 이 null 인 웹훅은 기존 만료를 덮지 않고 상태만 반영한다")
	void 만료가_비어_오면_기존_만료를_유지한다() {
		subscriptionService.grant(user.userId(), order);
		LocalDateTime estimated = rowOf(order).getExpiresAt();

		receive(statusChanged(order, FIRST, null, snapshot(IN_GRACE_PERIOD, null, true)));

		assertRow(IN_GRACE_PERIOD, estimated, FIRST);
	}

	@Test
	@Verification("subscription-017")
	@DisplayName("S9 — autoRenew 가 null 인 웹훅도 기존 값을 유지한다")
	void 자동_갱신이_비어_오면_기존_값을_유지한다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(ACTIVE, LATER_EXPIRY, false)));

		receive(statusChanged(order, FIRST.plusDays(1), null, snapshot(ACTIVE, LATER_EXPIRY, null)));

		assertThat(rowOf(order).isAutoRenew()).isFalse();
	}

	@Test
	@Verification("subscription-018")
	@DisplayName("S9 — occurredAt 이 null 인 웹훅은 반영되지만 순서 기준값은 그대로다")
	void 발생_시각이_비어_오면_기준값을_유지한다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(ACTIVE, LATER_EXPIRY, true)));

		receive(statusChanged(order, null, null, snapshot(PAUSED, LATER_EXPIRY, true)));

		assertRow(PAUSED, LATER_EXPIRY, FIRST);
	}

	@Test
	@Verification("subscription-019")
	@DisplayName("S10 — previous 가 우리 상태와 다르면 유실을 남기되 반영은 그대로 진행한다")
	void 직전_상태가_다르면_경고하고_반영한다(CapturedOutput output) {
		subscriptionService.grant(user.userId(), order);

		receive(statusChanged(order, FIRST, snapshot(ON_HOLD, null, true), snapshot(ACTIVE, LATER_EXPIRY, true)));

		assertThat(output.getOut()).contains("WARN").contains("웹훅을 놓쳤다");
		assertRow(ACTIVE, LATER_EXPIRY, FIRST);
	}

	@Test
	@Verification("subscription-019")
	@DisplayName("S10 — previous 가 우리 상태와 같으면 유실 경보를 남기지 않는다")
	void 직전_상태가_같으면_경고하지_않는다(CapturedOutput output) {
		subscriptionService.grant(user.userId(), order);

		receive(statusChanged(order, FIRST, snapshot(ACTIVE, null, true), snapshot(PAUSED, null, true)));

		assertThat(output.getOut()).doesNotContain("웹훅을 놓쳤다");
		assertThat(rowOf(order).getSubscriptionStatus()).isEqualTo(PAUSED);
	}

	@Test
	@Verification("subscription-019")
	@DisplayName("S10 — previous 가 생략된 페이로드는 정상 처리되고 유실로 읽히지 않는다")
	void 직전_상태가_없으면_유실이_아니다(CapturedOutput output) {
		subscriptionService.grant(user.userId(), order);

		receive(statusChanged(order, FIRST, null, snapshot(ACTIVE, null, true)));

		assertThat(output.getOut()).doesNotContain("웹훅을 놓쳤다");
		assertThat(rowOf(order).getLastWebhookOccurredAt()).isEqualTo(FIRST);
	}

	@Test
	@Verification("subscription-059")
	@DisplayName("유실 경고 로그에 주문 식별자 원문이 실리지 않는다")
	void 유실_경고에_주문_식별자_원문이_없다(CapturedOutput output) {
		subscriptionService.grant(user.userId(), order);

		receive(statusChanged(order, FIRST, snapshot(ON_HOLD, null, true), snapshot(ACTIVE, LATER_EXPIRY, true)));

		assertThat(output.getOut()).doesNotContain(order);
	}

	@Test
	@Verification("subscription-020")
	@DisplayName("S11 — 모르는 주문의 웹훅은 구독을 만들지 않고 조용히 무시된다")
	void 모르는_주문의_웹훅은_무시한다() {
		ThrowingCallable unknown = () -> receive(statusChanged("unknown-order-id", FIRST, null,
			snapshot(ACTIVE, LATER_EXPIRY, true)));

		assertThatCode(unknown).doesNotThrowAnyException();
		assertThat(subscriptionRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-020")
	@DisplayName("S11 — 다른 주문의 웹훅은 내 구독을 건드리지 않는다")
	void 다른_주문의_웹훅은_내_구독을_건드리지_않는다() {
		subscriptionService.grant(user.userId(), order);

		receive(statusChanged("some-other-order", FIRST, null, snapshot(EXPIRED, null, false)));

		assertThat(rowOf(order).getSubscriptionStatus()).isEqualTo(ACTIVE);
	}

	@ParameterizedTest(name = "변경 사유 [{0}]")
	@ValueSource(strings = {"RENEWED", "CANCELED", "REVOKED", "RESTARTED", "AUTO_RENEW_DISABLED", "UNLISTED_REASON"})
	@Verification("subscription-022")
	@DisplayName("변경 사유가 무엇이든 변경 후 상태 · 만료 시각 · 발생 시각을 같은 규칙으로 반영한다")
	void 변경_사유로_분기하지_않는다(String changeReason) {
		subscriptionService.grant(user.userId(), order);

		receive(new SubscriptionWebhook("subscription.status_changed", FIRST, order, changeReason,
			snapshot(ACTIVE, null, true), snapshot(EXPIRED, LATER_EXPIRY, false)));

		assertRow(EXPIRED, LATER_EXPIRY, FIRST);
	}

	@Test
	@Verification("subscription-023")
	@DisplayName("반영한 웹훅은 변경 사유 · 발생 시각 · 웹훅이 준 변경 전후 상태와 함께 반영 이력을 남긴다")
	void 반영한_웹훅은_반영_이력을_남긴다() {
		subscriptionService.grant(user.userId(), order);
		LocalDateTime previousExpiry = LocalDateTime.of(2026, 10, 1, 0, 0);

		receive(statusChanged(order, FIRST, snapshot(ACTIVE, previousExpiry, true),
			snapshot(EXPIRED, LATER_EXPIRY, false)));

		assertThat(historiesOf(order)).singleElement().satisfies(history -> {
			assertThat(history)
				.extracting(SubscriptionHistoryEntity::getSource, SubscriptionHistoryEntity::getUserId,
					SubscriptionHistoryEntity::getChangeReason, SubscriptionHistoryEntity::getOccurredAt,
					SubscriptionHistoryEntity::getResult)
				.containsExactly(SubscriptionHistorySource.WEBHOOK, null, "RENEWED", FIRST,
					SubscriptionHistoryResult.APPLIED);
			assertThat(List.of(history.getBefore(), history.getAfter()))
				.extracting(SubscriptionSnapshot::getStatus, SubscriptionSnapshot::getExpiresAt,
					SubscriptionSnapshot::getAutoRenew)
				.containsExactly(tuple("ACTIVE", previousExpiry, true), tuple("EXPIRED", LATER_EXPIRY, false));
		});
	}

	@Test
	@Verification("subscription-024")
	@DisplayName("순서로 무시한 웹훅은 순서로 무시 이력을 남긴다")
	void 순서로_무시한_웹훅은_무시_이력을_남긴다() {
		subscriptionService.grant(user.userId(), order);
		receive(statusChanged(order, FIRST, null, snapshot(ACTIVE, LATER_EXPIRY, true)));

		receive(statusChanged(order, FIRST.minusDays(1), null, snapshot(EXPIRED, null, false)));

		assertThat(historiesOf(order)).extracting(SubscriptionHistoryEntity::getResult)
			.containsExactly(SubscriptionHistoryResult.APPLIED, SubscriptionHistoryResult.OUTDATED);
	}

	@Test
	@Verification("subscription-024")
	@DisplayName("모르는 주문의 웹훅도 모르는 주문 이력을 남긴다 — 구독은 만들지 않는다")
	void 모르는_주문의_웹훅도_이력을_남긴다() {
		receive(statusChanged("unknown-order-id", FIRST, null, snapshot(ACTIVE, LATER_EXPIRY, true)));

		assertThat(historiesOf("unknown-order-id")).extracting(SubscriptionHistoryEntity::getResult)
			.containsExactly(SubscriptionHistoryResult.UNKNOWN_ORDER);
		assertThat(subscriptionRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-026")
	@DisplayName("웹훅에 비어 온 값은 이력에도 비워 둔다")
	void 비어_온_값은_이력에도_비워_둔다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook sparse = new SubscriptionWebhook("subscription.status_changed", null, order, null, null,
			snapshot(PAUSED, null, null));

		receive(sparse);

		assertThat(historiesOf(order)).singleElement().satisfies(history -> assertThat(Arrays.asList(
				history.getChangeReason(), history.getOccurredAt(), history.getBefore(),
				history.getAfter().getExpiresAt(), history.getAfter().getAutoRenew()))
			.containsOnlyNulls());
	}

	@Test
	@Verification("subscription-027")
	@DisplayName("인증 실패로 거부한 웹훅은 이력을 남기지 않는다")
	void 인증_실패_웹훅은_이력을_남기지_않는다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook webhook = statusChanged(order, FIRST, null, snapshot(EXPIRED, null, false));

		failQuietly(() -> subscriptionStatusService.handleWebhook("Basic wrong-secret", webhook));

		assertThat(subscriptionHistoryRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-027")
	@DisplayName("형식 오류로 거부한 웹훅은 이력을 남기지 않는다")
	void 형식_오류_웹훅은_이력을_남기지_않는다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook unknown = statusChanged(order, FIRST, null,
			new SubscriptionWebhook.Snapshot("TOSS_INVENTED_THIS", null, true));

		failQuietly(() -> subscriptionStatusService.handleWebhook(AUTH_HEADER, unknown));

		assertThat(subscriptionHistoryRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-027")
	@DisplayName("콜백 URL 등록 검증 이벤트는 이력을 남기지 않는다")
	void 등록_검증_이벤트는_이력을_남기지_않는다() {
		SubscriptionWebhook registration = new SubscriptionWebhook(SubscriptionWebhook.REGISTRATION_VERIFICATION,
			null, null, null, null, null);

		receive(registration);

		assertThat(subscriptionHistoryRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-031")
	@DisplayName("이력을 남기지 못하면 웹훅도 반영하지 않고 실패한다")
	void 이력을_남기지_못하면_반영하지_않는다() {
		subscriptionService.grant(user.userId(), order);
		SubscriptionWebhook oversized = new SubscriptionWebhook("subscription.status_changed", FIRST, order,
			"R".repeat(41), null, snapshot(EXPIRED, LATER_EXPIRY, false));

		failQuietly(() -> receive(oversized));

		assertThat(rowOf(order))
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(ACTIVE, null);
	}

	@Test
	@Verification("subscription-028")
	@DisplayName("재확인으로 보정하면 사용자 · 우리가 알던 값 · 클라이언트가 준 값과 함께 재확인 이력을 남긴다")
	void 보정한_재확인은_재확인_이력을_남긴다() {
		LocalDateTime knownExpiry = staleSubscription(LocalDateTime.of(2026, 7, 1, 0, 0));

		subscriptionStatusService.recheck(user, recheck(order, PAUSED, null, false));

		assertThat(recheckHistoriesOf(order)).singleElement().satisfies(history -> {
			assertThat(history)
				.extracting(SubscriptionHistoryEntity::getUserId, SubscriptionHistoryEntity::getChangeReason,
					SubscriptionHistoryEntity::getOccurredAt, SubscriptionHistoryEntity::getResult)
				.containsExactly(user.userId(), null, null, SubscriptionHistoryResult.APPLIED);
			assertThat(List.of(history.getBefore(), history.getAfter()))
				.extracting(SubscriptionSnapshot::getStatus, SubscriptionSnapshot::getExpiresAt,
					SubscriptionSnapshot::getAutoRenew)
				.containsExactly(tuple("ACTIVE", knownExpiry, true), tuple("PAUSED", null, false));
		});
	}

	@Test
	@Verification("subscription-029")
	@DisplayName("보정하지 않은 재확인은 이력을 남기지 않는다")
	void 보정하지_않은_재확인은_이력을_남기지_않는다() {
		subscriptionService.grant(user.userId(), order);

		subscriptionStatusService.recheck(user, recheck(order, EXPIRED, LATER_EXPIRY, false));

		assertThat(subscriptionHistoryRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-029")
	@DisplayName("남의 주문과 모르는 주문의 재확인은 이력을 남기지 않는다")
	void 남의_주문과_모르는_주문의_재확인은_이력을_남기지_않는다() {
		staleSubscription(LocalDateTime.of(2026, 7, 1, 0, 0));
		UserContext stranger = new UserContext(SubscriptionFixture.newUserId());

		subscriptionStatusService.recheck(stranger, recheck(order, PAUSED, LATER_EXPIRY, false));
		subscriptionStatusService.recheck(user, recheck("no-such-order", PAUSED, LATER_EXPIRY, false));

		assertThat(subscriptionHistoryRepository.findAll()).extracting(SubscriptionHistoryEntity::getSource)
			.containsOnly(SubscriptionHistorySource.WEBHOOK);
	}

	@Test
	@Verification("subscription-029")
	@DisplayName("형식 오류로 거부한 재확인은 이력을 남기지 않는다")
	void 형식_오류_재확인은_이력을_남기지_않는다() {
		staleSubscription(LocalDateTime.of(2026, 7, 1, 0, 0));
		SubscriptionRecheck unknown = new SubscriptionRecheck(order, "NOT_A_STATUS", LATER_EXPIRY, true);

		failQuietly(() -> subscriptionStatusService.recheck(user, unknown));

		assertThat(recheckHistoriesOf(order)).isEmpty();
	}

	@Test
	@Verification({"subscription-037", "subscription-040"})
	@DisplayName("S16 — 재확인은 상태·만료를 보정해도 웹훅 순서 기준값을 건드리지 않는다")
	void 재확인은_웹훅_기준값을_건드리지_않는다() {
		LocalDateTime webhookAt = LocalDateTime.of(2026, 7, 1, 0, 0);
		staleSubscription(webhookAt);
		LocalDateTime corrected = LocalDateTime.now().plusDays(30).withNano(0);

		subscriptionStatusService.recheck(user, recheck(order, ACTIVE, corrected, true));

		assertThat(rowOf(order))
			.extracting(SubscriptionEntity::getExpiresAt, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(corrected, webhookAt);
	}

	@Test
	@Verification("subscription-040")
	@DisplayName("재확인으로 보정한 뒤에 온 더 나중 웹훅이 보정을 이긴다")
	void 보정_뒤의_웹훅이_이긴다() {
		LocalDateTime webhookAt = LocalDateTime.of(2026, 7, 1, 0, 0);
		staleSubscription(webhookAt);
		subscriptionStatusService.recheck(user, recheck(order, ACTIVE, LocalDateTime.now().plusDays(30), true));

		receive(statusChanged(order, webhookAt.plusSeconds(1), null,
			snapshot(EXPIRED, LocalDateTime.of(2026, 7, 15, 0, 0), false)));

		assertThat(rowOf(order).getSubscriptionStatus()).isEqualTo(EXPIRED);
	}

	@Test
	@Verification("subscription-039")
	@DisplayName("S16 — 재확인의 expiresAt 이 null 이면 기존 만료를 유지한다")
	void 재확인_만료가_비면_기존_만료를_유지한다() {
		LocalDateTime webhookAt = LocalDateTime.of(2026, 7, 1, 0, 0);
		LocalDateTime knownExpiry = staleSubscription(webhookAt);

		subscriptionStatusService.recheck(user, recheck(order, PAUSED, null, false));

		assertThat(rowOf(order))
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt,
				SubscriptionEntity::isAutoRenew)
			.containsExactly(PAUSED, knownExpiry, false);
	}

	@Test
	@Verification("subscription-043")
	@DisplayName("S16 — 미확인이 아닌 구독은 재확인해도 아무것도 바뀌지 않는다")
	void 미확인이_아니면_보정하지_않는다() {
		subscriptionService.grant(user.userId(), order);
		LocalDateTime estimated = rowOf(order).getExpiresAt();

		subscriptionStatusService.recheck(user, recheck(order, EXPIRED, LocalDateTime.of(2020, 1, 1, 0, 0), false));

		assertThat(rowOf(order))
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getExpiresAt)
			.containsExactly(ACTIVE, estimated);
	}

	@Test
	@Verification("subscription-044")
	@DisplayName("S16 — 모르는 주문으로 재확인하면 오류 없이 무동작이다")
	void 모르는_주문의_재확인은_무동작이다() {
		ThrowingCallable unknown = () -> subscriptionStatusService.recheck(user,
			recheck("no-such-order", ACTIVE, LATER_EXPIRY, true));

		assertThatCode(unknown).doesNotThrowAnyException();
		assertThat(subscriptionRepository.count()).isZero();
	}

	@Test
	@Verification("subscription-044")
	@DisplayName("S16 — 남의 주문을 지목한 재확인은 보정하지 않는다")
	void 남의_주문은_보정하지_않는다() {
		LocalDateTime webhookAt = LocalDateTime.of(2026, 7, 1, 0, 0);
		LocalDateTime knownExpiry = staleSubscription(webhookAt);
		UserContext stranger = new UserContext(SubscriptionFixture.newUserId());

		ThrowingCallable foreign = () -> subscriptionStatusService.recheck(stranger,
			recheck(order, PAUSED, LATER_EXPIRY, false));

		assertThatCode(foreign).doesNotThrowAnyException();
		assertRow(ACTIVE, knownExpiry, webhookAt);
	}

	@Test
	@Verification("subscription-042")
	@DisplayName("S16 — 재확인은 지목한 주문의 계약만 보정한다")
	void 지목한_계약만_보정한다() {
		staleSubscription(LocalDateTime.of(2026, 7, 1, 0, 0));
		String second = SubscriptionFixture.orderId("latest");
		subscriptionService.grant(user.userId(), second);
		LocalDateTime secondExpiry = rowOf(second).getExpiresAt();

		subscriptionStatusService.recheck(user, recheck(order, PAUSED, LATER_EXPIRY, false));

		assertThat(List.of(rowOf(order).getSubscriptionStatus(), rowOf(second).getSubscriptionStatus(),
			rowOf(second).getExpiresAt()))
			.containsExactly(PAUSED, ACTIVE, secondExpiry);
	}

	@Test
	@Verification("subscription-046")
	@DisplayName("S16 — 모르는 상태 값으로 재확인하면 COMMON_001 이다")
	void 모르는_상태_값의_재확인은_COMMON_001_이다() {
		staleSubscription(LocalDateTime.of(2026, 7, 1, 0, 0));
		SubscriptionRecheck unknown = new SubscriptionRecheck(order, "NOT_A_STATUS", LATER_EXPIRY, true);

		ThrowingCallable recheck = () -> subscriptionStatusService.recheck(user, unknown);

		assertRejected(recheck, ErrorType.INVALID_REQUEST);
	}

	@Test
	@Verification("subscription-038")
	@DisplayName("보정하면 클라이언트 값으로 보정했다는 경고 로그를 남긴다")
	void 보정하면_경고한다(CapturedOutput output) {
		staleSubscription(LocalDateTime.of(2026, 7, 1, 0, 0));

		subscriptionStatusService.recheck(user, recheck(order, ACTIVE, LATER_EXPIRY, true));

		assertThat(output.getOut()).contains("WARN").contains("클라이언트 값으로 구독을 임시 보정했다");
	}
}
