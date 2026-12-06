package kang20.ytcreator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.config.ScheduledTaskHolder;

class SchedulingWiringTest extends ContextTest {

	@Autowired
	private ScheduledTaskHolder scheduledTaskHolder;

	@Test
	@Verification({"job-035", "job-044"})
	@DisplayName("job 스케줄러의 재요청 · 마감 확인이 앱 스케줄에 등록된다")
	void 재요청과_마감_확인이_스케줄에_등록된다() {
		List<String> tasks = scheduledTaskHolder.getScheduledTasks().stream()
			.map(task -> task.getTask().toString())
			.toList();

		assertThat(tasks).anyMatch(task -> task.endsWith("JobScheduler.redispatchStalled"))
			.anyMatch(task -> task.endsWith("JobScheduler.closeOverdue"));
	}
}
