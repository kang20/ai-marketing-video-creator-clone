package kang20.ytcreator.domain.alarm.service;

import java.util.Optional;
import kang20.ytcreator.domain.alarm.config.AlarmConfig;
import kang20.ytcreator.domain.alarm.model.AlarmSubject;
import kang20.ytcreator.domain.alarm.model.SendResult;
import kang20.ytcreator.domain.auth.service.AnonymousKeyService;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.UniqueRace;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmDispatchService {

	static final String NO_ANONYMOUS_KEY = "받는 사람의 익명키를 찾을 수 없다";

	private final AlarmHistoryWriter alarmHistoryWriter;
	private final AnonymousKeyService anonymousKeyService;
	private final TossAlarmSender tossAlarmSender;

	@Async(AlarmConfig.ALARM_EXECUTOR)
	public void dispatch(Long jobId, Long userId, JobNotice notice) {
		AlarmSubject subject = AlarmSubject.of(jobId);

		Optional<Long> historyId = tryCreate(subject, notice.key(), userId);
		if (historyId.isEmpty()) {
			log.info("[alarm] 이미 자리를 잡은 알림이다 — 다시 보내지 않는다. subject={}, notice={}",
				subject.value(), notice.key());
			return;
		}

		SendResult result = send(userId, notice);
		alarmHistoryWriter.updateHistory(historyId.get(), result);
		if (!result.accepted()) {
			log.warn("[alarm] 접수되지 않았다. subject={}, notice={}, reason={}",
				subject.value(), notice.key(), result.failureReason());
		}
	}

	private Optional<Long> tryCreate(AlarmSubject subject, Notice notice, Long userId) {
		return UniqueRace.firstWriterWins(
			() -> Optional.of(alarmHistoryWriter.create(subject, notice, userId)),
			() -> Optional.of(Optional.empty()),
			subject.value());
	}

	private SendResult send(Long userId, JobNotice notice) {
		return anonymousKeyService.findAnonymousKey(userId)
			.map(anonymousKey -> tossAlarmSender.send(anonymousKey, notice))
			.orElseGet(() -> SendResult.unsent(NO_ANONYMOUS_KEY));
	}
}
