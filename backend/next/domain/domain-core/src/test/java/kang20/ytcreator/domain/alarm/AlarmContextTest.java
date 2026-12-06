package kang20.ytcreator.domain.alarm;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.Optional;
import kang20.ytcreator.domain.alarm.model.AlarmSubject;
import kang20.ytcreator.domain.alarm.model.SendResult;
import kang20.ytcreator.domain.alarm.service.TossAlarmSender;
import kang20.ytcreator.domain.auth.service.AnonymousKeyService;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryEntity;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

public abstract class AlarmContextTest extends JobContextTest {

	protected static final String ANON_KEY = "anon-key-원문";

	@MockitoBean
	protected AnonymousKeyService anonymousKeyService;

	@MockitoBean
	protected TossAlarmSender tossAlarmSender;

	@Autowired
	protected AlarmHistoryRepository alarmHistoryRepository;

	@BeforeEach
	void prepareAlarm() {
		alarmHistoryRepository.deleteAll();
		when(anonymousKeyService.findAnonymousKey(any())).thenReturn(Optional.of(ANON_KEY));
		when(tossAlarmSender.send(anyString(), any())).thenReturn(SendResult.accepted(AlarmFixture.TEMPLATE_CODE));
	}

	protected Optional<AlarmHistoryEntity> stored(Long jobId, Notice notice) {
		return alarmHistoryRepository.findBySubjectAndNotice(AlarmSubject.of(jobId).value(), notice.name());
	}
}
