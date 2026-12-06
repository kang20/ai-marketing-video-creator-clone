package kang20.ytcreator.domain.job.model.chain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CriteriaTest {

	@Test
	@Verification("job-033")
	@DisplayName("멈춤 시간은 0 보다 길어야 한다")
	void 멈춤_시간은_양수다() {
		ThrowingCallable zero = () -> new RedispatchCriteria(Duration.ZERO, 2);

		assertThatThrownBy(zero).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-033")
	@DisplayName("재요청 한도는 1 이상이다 — 다시 맡기지 않을 상태에는 재요청 기준을 두지 않는다")
	void 재요청_한도는_1_이상이다() {
		ThrowingCallable none = () -> new RedispatchCriteria(Duration.ofMinutes(30), 0);

		assertThatThrownBy(none).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-043")
	@DisplayName("마감 시간은 0 보다 길어야 한다")
	void 마감_시간은_양수다() {
		ThrowingCallable negative = () -> new DeadlineCriteria(Duration.ofHours(-1), FailureException.PROCESSING_TIMEOUT);

		assertThatThrownBy(negative).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-043")
	@DisplayName("마감 기준에는 실패 예외가 있어야 한다 — 귀책은 실패 예외로만 판별한다")
	void 마감_기준에는_실패_예외가_있어야_한다() {
		ThrowingCallable noFailure = () -> new DeadlineCriteria(Duration.ofHours(2), null);

		assertThatThrownBy(noFailure).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("job-087")
	@DisplayName("링크를 담을 산출물의 이름은 비어 있을 수 없다")
	void 산출물_이름은_비어_있을_수_없다() {
		ThrowingCallable blank = () -> LinkTarget.readable(" ");

		assertThatThrownBy(blank).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-087")
	@DisplayName("산출물 이름 없이는 링크를 담을 수 없다")
	void 산출물_이름은_필수다() {
		ThrowingCallable none = () -> LinkTarget.writable(null);

		assertThatThrownBy(none).isInstanceOf(IllegalArgumentException.class);
	}
}
