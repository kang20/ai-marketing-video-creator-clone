package kang20.ytcreator.model.job;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoticeTest {

	@Test
	@DisplayName("알림 키는 대본 준비 · 영상 준비 · 작업 실패 셋이다")
	void 알림_키는_셋이다() {
		Notice[] notices = Notice.values();

		assertThat(notices).containsExactly(Notice.SCRIPT_READY, Notice.VIDEO_READY, Notice.JOB_FAILED);
	}
}
