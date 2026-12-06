package kang20.ytcreator.storage.db.alarm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.model.alarm.DispatchOutcome;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@Tag("context")
@DataJpaTest
class AlarmHistoryRepositoryTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 11, 12, 0);

	private static final String SUBJECT = "4242";

	private static final Long USER = 7L;

	@Autowired
	private AlarmHistoryRepository repository;

	@Test
	@DisplayName("발송 이력은 알림 대상 · 알림 키 · 사용자 · 발송 코드 · 발송 결과 · 실패 사유 · 발송 시각을 그대로 왕복한다")
	void 왕복() {
		AlarmHistoryEntity dispatch = new AlarmHistoryEntity(SUBJECT, Notice.JOB_FAILED, USER, NOW);
		dispatch.fail("ytc-job-failed", "시간 초과", NOW.plusSeconds(3));
		repository.saveAndFlush(dispatch);

		Optional<AlarmHistoryEntity> found = repository.findBySubjectAndNotice(SUBJECT, Notice.JOB_FAILED.name());

		assertThat(found).hasValueSatisfying(row -> assertThat(row)
			.extracting(AlarmHistoryEntity::getSubject, AlarmHistoryEntity::getNotice, AlarmHistoryEntity::getUserId,
				AlarmHistoryEntity::getTemplateCode, AlarmHistoryEntity::getOutcome,
				AlarmHistoryEntity::getFailureReason, AlarmHistoryEntity::getDispatchedAt)
			.containsExactly(SUBJECT, Notice.JOB_FAILED, USER, "ytc-job-failed", DispatchOutcome.FAILED, "시간 초과",
				NOW.plusSeconds(3)));
	}

	@Test
	@Verification("alarm-005")
	@DisplayName("같은 알림 대상의 같은 알림 키는 한 행만 저장된다")
	void 같은_대상의_같은_알림_키는_한_행뿐이다() {
		repository.saveAndFlush(new AlarmHistoryEntity(SUBJECT, Notice.SCRIPT_READY, USER, NOW));

		ThrowingCallable again =
			() -> repository.saveAndFlush(new AlarmHistoryEntity(SUBJECT, Notice.SCRIPT_READY, USER, NOW));

		assertThatThrownBy(again).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("alarm-004")
	@DisplayName("같은 알림 대상이라도 알림 키가 다르면 각각 저장된다")
	void 알림_키가_다르면_각각_저장된다() {
		repository.saveAndFlush(new AlarmHistoryEntity(SUBJECT, Notice.SCRIPT_READY, USER, NOW));

		repository.saveAndFlush(new AlarmHistoryEntity(SUBJECT, Notice.VIDEO_READY, USER, NOW));

		assertThat(repository.count()).isEqualTo(2);
	}

	@Test
	@Verification("alarm-039")
	@DisplayName("이력이 있는 알림 대상 · 알림 키는 있다고 답한다")
	void 이력이_있으면_있다고_답한다() {
		repository.saveAndFlush(new AlarmHistoryEntity(SUBJECT, Notice.SCRIPT_READY, USER, NOW));

		boolean exists = repository.existsBySubjectAndNotice(SUBJECT, Notice.SCRIPT_READY.name());

		assertThat(exists).isTrue();
	}

	@Test
	@Verification("alarm-038")
	@DisplayName("이력이 없는 알림 대상 · 알림 키는 없다고 답한다")
	void 이력이_없으면_없다고_답한다() {
		repository.saveAndFlush(new AlarmHistoryEntity(SUBJECT, Notice.SCRIPT_READY, USER, NOW));

		boolean exists = repository.existsBySubjectAndNotice(SUBJECT, Notice.VIDEO_READY.name());

		assertThat(exists).isFalse();
	}
}
