package kang20.ytcreator.domain.alarm.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("알림 대상(AlarmSubject)")
class AlarmSubjectTest {

	@Test
	@DisplayName("작업 번호를 불투명 문자열로 감싼다")
	void 작업_번호를_감싼다() {
		AlarmSubject subject = AlarmSubject.of(42L);

		assertThat(subject.value()).isEqualTo("42");
	}

	@Test
	@Verification("alarm-024")
	@DisplayName("빈 값은 만들 수 없다 — 중복 방지 키의 절반이라 비면 키가 성립하지 않는다")
	void 빈_값을_거부한다() {
		ThrowingCallable blank = () -> new AlarmSubject(" ");

		assertThatThrownBy(blank).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("alarm-024")
	@DisplayName("값이 없는 알림 대상은 만들 수 없다")
	void 없는_값을_거부한다() {
		ThrowingCallable missing = () -> new AlarmSubject(null);

		assertThatThrownBy(missing).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("alarm-024")
	@DisplayName("작업 번호가 비어 있으면 알림 대상을 만들 수 없다")
	void 작업_번호가_없으면_거부한다() {
		ThrowingCallable missing = () -> AlarmSubject.of(null);

		assertThatThrownBy(missing).isInstanceOf(NullPointerException.class);
	}
}
