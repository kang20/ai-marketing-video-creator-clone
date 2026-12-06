package kang20.ytcreator.domain.job.model.chain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.Map;
import kang20.ytcreator.domain.job.NoticeChain;
import kang20.ytcreator.domain.job.NoticeChain.NoticeState;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoticeSpecTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 11, 12, 0);

	private static final Job JOB =
		new Job(17L, 42L, NoticeChain.PRODUCT, NoticeState.DRAFTED, NOW, 0, null, NOW, null, null, null);

	private final NoticeChain chain = new NoticeChain();

	@Test
	@Verification("job-120")
	@DisplayName("템플릿 변수를 정한 알림 선언은 상품이 채운 값으로 알림을 만든다")
	void 변수를_정한_선언은_상품이_채운_값으로_만든다() {
		NoticeSpec spec = NoticeSpec.of(Notice.SCRIPT_READY, NoticeChain::draftVariables);

		JobNotice notice = spec.resolve(chain, JOB);

		assertThat(notice).isEqualTo(new JobNotice(Notice.SCRIPT_READY, Map.of(NoticeChain.TITLE, "작업 17")));
	}

	@Test
	@Verification("job-121")
	@DisplayName("템플릿 변수를 정하지 않은 알림 선언은 변수 없는 알림을 만든다")
	void 변수를_정하지_않은_선언은_변수_없는_알림을_만든다() {
		NoticeSpec spec = NoticeSpec.of(Notice.VIDEO_READY);

		JobNotice notice = spec.resolve(chain, JOB);

		assertThat(notice.variables()).isEmpty();
	}

	@Test
	@DisplayName("상품이 템플릿 변수를 비워 돌려주면 변수 없는 알림을 만든다")
	void 상품이_변수를_비워_돌려주면_변수가_없다() {
		NoticeSpec spec = NoticeSpec.of(Notice.SCRIPT_READY, (NoticeChain product, Job job) -> null);

		JobNotice notice = spec.resolve(chain, JOB);

		assertThat(notice.variables()).isEmpty();
	}

	@Test
	@DisplayName("알림 키 없는 알림 선언은 만들 수 없다")
	void 알림_키는_필수다() {
		ThrowingCallable keyless = () -> NoticeSpec.of(null);

		assertThatThrownBy(keyless).isInstanceOf(NullPointerException.class);
	}

	@Test
	@DisplayName("템플릿 변수를 채우는 방법 없이 변수를 정할 수 없다")
	void 변수를_채우는_방법은_필수다() {
		ThrowingCallable empty = () -> NoticeSpec.of(Notice.SCRIPT_READY, null);

		assertThatThrownBy(empty).isInstanceOf(NullPointerException.class);
	}
}
