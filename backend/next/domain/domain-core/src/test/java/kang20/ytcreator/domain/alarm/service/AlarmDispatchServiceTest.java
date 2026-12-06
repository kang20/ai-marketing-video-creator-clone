package kang20.ytcreator.domain.alarm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.Optional;
import kang20.ytcreator.domain.alarm.AlarmContextTest;
import kang20.ytcreator.domain.alarm.AlarmFixture;
import kang20.ytcreator.domain.alarm.model.AlarmSubject;
import kang20.ytcreator.domain.alarm.model.SendResult;
import kang20.ytcreator.model.alarm.DispatchOutcome;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

class AlarmDispatchServiceTest extends AlarmContextTest {

	private static final Long USER = 7L;

	private static final String REJECTED = "5004 승인되지 않은 템플릿";

	@Autowired
	private AlarmDispatchService alarmDispatchService;

	private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

	private Long jobId;

	@BeforeEach
	void setUp() {
		jobId = AlarmFixture.newJobId();
		logs.start();
		serviceLogger().addAppender(logs);
	}

	@AfterEach
	void tearDown() {
		serviceLogger().detachAppender(logs);
		logs.stop();
	}

	@Test
	@Verification("alarm-006")
	@DisplayName("완료 사실이 오면 익명키 원문으로 발송하고 접수 결과를 남긴다")
	void 익명키_원문으로_발송한다() {
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		verify(tossAlarmSender).send(ANON_KEY, AlarmFixture.SCRIPT_READY);
	}

	@Test
	@Verification({"alarm-009", "alarm-021"})
	@DisplayName("접수되면 발송 결과가 접수이고 사유가 없는 이력을 남긴다")
	void 접수되면_접수_이력을_남긴다() {
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(stored(jobId, Notice.SCRIPT_READY)).hasValueSatisfying(sent -> assertThat(sent)
			.extracting(AlarmHistoryEntity::getSubject, AlarmHistoryEntity::getNotice,
				AlarmHistoryEntity::getUserId, AlarmHistoryEntity::getOutcome, AlarmHistoryEntity::getFailureReason)
			.containsExactly(AlarmSubject.of(jobId).value(), Notice.SCRIPT_READY, USER, DispatchOutcome.SENT, null));
	}

	@Test
	@Verification("alarm-003")
	@DisplayName("같은 작업의 같은 종류는 두 번 보내지 않는다 — 재투입이 완료 통지 경로를 다시 태운다")
	void 같은_사건은_한_번만_보낸다() {
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		verify(tossAlarmSender, times(1)).send(anyString(), any());
	}

	@Test
	@Verification("alarm-003")
	@DisplayName("같은 작업의 같은 종류 사건이 다시 와도 이력은 하나만 남는다")
	void 같은_사건의_이력은_하나다() {
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		assertThat(alarmHistoryRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("alarm-004")
	@DisplayName("같은 작업이라도 종류가 다르면 각각 보낸다")
	void 종류가_다르면_각각_보낸다() {
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		verify(tossAlarmSender).send(ANON_KEY, AlarmFixture.SCRIPT_READY);
		verify(tossAlarmSender).send(ANON_KEY, AlarmFixture.VIDEO_READY);
	}

	@Test
	@Verification("alarm-004")
	@DisplayName("같은 작업이라도 종류가 다르면 이력도 각각 남는다")
	void 종류가_다르면_이력도_각각_남는다() {
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		assertThat(alarmHistoryRepository.count()).isEqualTo(2);
	}

	@Test
	@Verification("alarm-018")
	@DisplayName("접수되지 않으면 접수 안 됨과 사유를 이력에 남긴다")
	void 접수되지_않으면_사유를_남긴다() {
		rejectedBy(REJECTED);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(stored(jobId, Notice.SCRIPT_READY)).hasValueSatisfying(failed -> assertThat(failed)
			.extracting(AlarmHistoryEntity::getOutcome, AlarmHistoryEntity::getFailureReason)
			.containsExactly(DispatchOutcome.FAILED, REJECTED));
	}

	@Test
	@Verification("alarm-018")
	@DisplayName("접수되지 않아도 이력이 남고 재시도하지 않는다")
	void 접수되지_않아도_다시_보내지_않는다() {
		rejectedBy(REJECTED);
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		verify(tossAlarmSender, times(1)).send(anyString(), any());
	}

	@Test
	@Verification("alarm-007")
	@DisplayName("익명키를 찾지 못하면 보내지 않고 그 사유를 남긴다")
	void 익명키가_없으면_사유를_남긴다() {
		when(anonymousKeyService.findAnonymousKey(USER)).thenReturn(Optional.empty());

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		assertThat(stored(jobId, Notice.VIDEO_READY)).hasValueSatisfying(failed -> assertThat(failed)
			.extracting(AlarmHistoryEntity::getOutcome, AlarmHistoryEntity::getFailureReason)
			.containsExactly(DispatchOutcome.FAILED, AlarmDispatchService.NO_ANONYMOUS_KEY));
	}

	@Test
	@Verification("alarm-007")
	@DisplayName("익명키를 찾지 못하면 토스를 부르지 않는다")
	void 익명키가_없으면_토스를_부르지_않는다() {
		when(anonymousKeyService.findAnonymousKey(USER)).thenReturn(Optional.empty());

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY);

		verify(tossAlarmSender, never()).send(anyString(), any());
	}

	@Test
	@Verification("alarm-031")
	@DisplayName("토스를 부른 발송은 접수되면 실어 보낸 발송 코드를 이력에 남긴다")
	void 접수된_발송은_발송_코드를_남긴다() {
		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(stored(jobId, Notice.SCRIPT_READY)).map(AlarmHistoryEntity::getTemplateCode).contains(AlarmFixture.TEMPLATE_CODE);
	}

	@Test
	@Verification("alarm-031")
	@DisplayName("토스를 부른 발송은 접수되지 않아도 실어 보낸 발송 코드를 이력에 남긴다")
	void 접수되지_않은_발송도_발송_코드를_남긴다() {
		rejectedBy(REJECTED);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(stored(jobId, Notice.SCRIPT_READY)).map(AlarmHistoryEntity::getTemplateCode).contains(AlarmFixture.TEMPLATE_CODE);
	}

	@Test
	@Verification("alarm-032")
	@DisplayName("토스를 부르지 않은 발송은 발송 코드가 비어 있다")
	void 토스를_부르지_않으면_발송_코드가_없다() {
		when(tossAlarmSender.send(anyString(), any())).thenReturn(SendResult.unsent(TossAlarmSender.DISABLED));

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(stored(jobId, Notice.SCRIPT_READY)).hasValueSatisfying(unsent -> assertThat(unsent.getTemplateCode()).isNull());
	}

	@Test
	@Verification("alarm-032")
	@DisplayName("익명키를 찾지 못한 발송은 발송 코드가 비어 있다")
	void 익명키가_없으면_발송_코드가_없다() {
		when(anonymousKeyService.findAnonymousKey(USER)).thenReturn(Optional.empty());

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(stored(jobId, Notice.SCRIPT_READY)).hasValueSatisfying(unsent -> assertThat(unsent.getTemplateCode()).isNull());
	}

	@Test
	@Verification("alarm-025")
	@DisplayName("실패 사유에 익명키 원문이 실리지 않는다 — 저장 방식을 되돌렸어도 비노출은 그대로다")
	void 실패_사유에_익명키가_없다() {
		rejectedBy("접수 거부");

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(stored(jobId, Notice.SCRIPT_READY)).hasValueSatisfying(failed ->
			assertThat(failed.getFailureReason()).doesNotContain(ANON_KEY));
	}

	@Test
	@DisplayName("접수되지 않은 발송은 경고 로그로 남긴다")
	void 접수되지_않으면_경고_로그를_남긴다() {
		rejectedBy(REJECTED);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(logs.list).filteredOn(event -> event.getLevel() == Level.WARN)
			.extracting(ILoggingEvent::getFormattedMessage)
			.singleElement().asString().contains(REJECTED);
	}

	@Test
	@Verification("alarm-025")
	@DisplayName("발송 로그에 익명키 원문이 실리지 않는다")
	void 로그에_익명키가_없다() {
		rejectedBy(REJECTED);

		alarmDispatchService.dispatch(jobId, USER, AlarmFixture.SCRIPT_READY);

		assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
			.noneMatch(message -> message.contains(ANON_KEY));
	}

	private void rejectedBy(String reason) {
		when(tossAlarmSender.send(anyString(), any()))
			.thenReturn(SendResult.rejected(AlarmFixture.TEMPLATE_CODE, reason));
	}

	private static Logger serviceLogger() {
		return (Logger) LoggerFactory.getLogger(AlarmDispatchService.class);
	}
}
