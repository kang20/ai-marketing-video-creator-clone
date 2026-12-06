package kang20.ytcreator.domain.alarm.service;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.alarm.model.AlarmSubject;
import kang20.ytcreator.domain.alarm.model.SendResult;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryEntity;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AlarmHistoryWriter {
	private final AlarmHistoryRepository alarmHistoryRepository;

	@Transactional
	public Long create(AlarmSubject subject, Notice notice, Long userId) {
		return alarmHistoryRepository
			.saveAndFlush(new AlarmHistoryEntity(subject.value(), notice, userId, LocalDateTime.now()))
			.getId();
	}

	@Transactional
	public void updateHistory(Long historyId, SendResult result) {
		AlarmHistoryEntity entity = alarmHistoryRepository.findById(historyId).orElseThrow();
		LocalDateTime now = LocalDateTime.now();
		if (result.accepted()) {
			entity.succeed(result.templateCode(), now);
		} else {
			entity.fail(result.templateCode(), result.failureReason(), now);
		}
	}
}
