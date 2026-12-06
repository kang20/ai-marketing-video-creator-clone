package kang20.ytcreator.storage.db.alarm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import kang20.ytcreator.model.alarm.DispatchOutcome;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("알림 발송(AlarmDispatch)")
class AlarmHistoryEntityTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 11, 12, 0);

	private static final String TEMPLATE_CODE = "ytc-script-ready";

	@Test
	@Verification("alarm-020")
	@DisplayName("자리를 잡은 직후는 아직 접수되지 않은 상태다 — 보내기 전에 먼저 잡기 때문이다")
	void 자리를_잡은_직후는_접수_안_됨이다() {
		AlarmHistoryEntity dispatch = created();

		assertThat(dispatch)
			.extracting(AlarmHistoryEntity::getOutcome, AlarmHistoryEntity::getFailureReason,
				AlarmHistoryEntity::getDispatchedAt)
			.containsExactly(DispatchOutcome.FAILED, null, NOW);
	}

	@Test
	@DisplayName("자리를 잡으면 알림 대상 · 알림 키 · 사용자를 담는다")
	void 자리는_대상과_알림_키와_사용자를_담는다() {
		AlarmHistoryEntity dispatch = created();

		assertThat(dispatch)
			.extracting(AlarmHistoryEntity::getSubject, AlarmHistoryEntity::getNotice, AlarmHistoryEntity::getUserId)
			.containsExactly("1", Notice.SCRIPT_READY, 9L);
	}

	@Test
	@Verification("alarm-021")
	@DisplayName("접수되면 사유가 지워진다")
	void 접수되면_사유가_지워진다() {
		AlarmHistoryEntity dispatch = created();
		dispatch.fail(TEMPLATE_CODE, "한 번 실패", NOW);

		dispatch.succeed(TEMPLATE_CODE, NOW.plusSeconds(1));

		assertThat(dispatch)
			.extracting(AlarmHistoryEntity::getOutcome, AlarmHistoryEntity::getFailureReason,
				AlarmHistoryEntity::getDispatchedAt)
			.containsExactly(DispatchOutcome.SENT, null, NOW.plusSeconds(1));
	}

	@Test
	@Verification("alarm-022")
	@DisplayName("긴 사유는 컬럼 길이에서 잘린다 — 잘리지 않으면 저장이 통째로 실패한다")
	void 긴_사유는_잘린다() {
		AlarmHistoryEntity dispatch = created();

		dispatch.fail(TEMPLATE_CODE, "가".repeat(500), NOW);

		assertThat(dispatch.getFailureReason()).hasSize(255);
	}

	@Test
	@Verification("alarm-023")
	@DisplayName("사유가 없어도 실패로 기록된다")
	void 사유가_없어도_기록된다() {
		AlarmHistoryEntity dispatch = created();

		dispatch.fail(null, null, NOW);

		assertThat(dispatch)
			.extracting(AlarmHistoryEntity::getOutcome, AlarmHistoryEntity::getFailureReason)
			.containsExactly(DispatchOutcome.FAILED, null);
	}

	@Test
	@Verification("alarm-031")
	@DisplayName("접수되지 않아도 실어 보낸 발송 코드를 남긴다")
	void 접수되지_않아도_발송_코드를_남긴다() {
		AlarmHistoryEntity dispatch = created();

		dispatch.fail(TEMPLATE_CODE, "5004 승인되지 않은 템플릿", NOW);

		assertThat(dispatch.getTemplateCode()).isEqualTo(TEMPLATE_CODE);
	}

	@Test
	@Verification("alarm-032")
	@DisplayName("자리를 잡은 직후는 발송 코드가 비어 있다")
	void 자리를_잡은_직후는_발송_코드가_없다() {
		AlarmHistoryEntity dispatch = created();

		assertThat(dispatch.getTemplateCode()).isNull();
	}

	@Test
	@Verification("alarm-024")
	@DisplayName("알림 대상 없이는 발송 자리를 잡을 수 없다")
	void 알림_대상은_필수다() {
		ThrowingCallable create = () -> new AlarmHistoryEntity(null, Notice.SCRIPT_READY, 9L, NOW);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}

	private static AlarmHistoryEntity created() {
		return new AlarmHistoryEntity("1", Notice.SCRIPT_READY, 9L, NOW);
	}
}
