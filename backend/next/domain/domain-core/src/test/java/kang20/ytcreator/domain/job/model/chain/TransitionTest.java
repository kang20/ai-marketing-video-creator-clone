package kang20.ytcreator.domain.job.model.chain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TransitionTest {

	@Test
	@Verification("job-005")
	@DisplayName("전이는 출발 상태 · 이벤트(actor) · 도착 상태를 한 줄로 기술한다")
	void 전이는_한_줄로_기술한다() {
		Transition transition = Transition.of(SampleState.WORKING, "워커 완료", Actor.WORKER, SampleState.REVIEW);

		assertThat(transition)
			.extracting(Transition::from, Transition::event, Transition::actor, Transition::to)
			.containsExactly(SampleState.WORKING, "워커 완료", Actor.WORKER, SampleState.REVIEW);
	}

	@Test
	@Verification("job-007")
	@DisplayName("같은 상태에 머무는 상품 전이는 만들 수 없다 — 같은 상태에 머무는 전이는 재요청뿐이다")
	void 제자리_전이는_만들_수_없다() {
		ThrowingCallable stay = () -> Transition.of(SampleState.WORKING, "다시", Actor.WORKER, SampleState.WORKING);

		assertThatThrownBy(stay).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-006")
	@DisplayName("이벤트 이름 없는 전이는 만들 수 없다 — 이벤트의 이름은 상품이 정한다")
	void 이벤트_이름은_필수다() {
		ThrowingCallable unnamed = () -> Transition.of(SampleState.WORKING, " ", Actor.WORKER, SampleState.REVIEW);

		assertThatThrownBy(unnamed).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-006")
	@DisplayName("빈 이벤트 이름으로는 전이를 만들 수 없다")
	void 빈_이벤트_이름은_만들_수_없다() {
		ThrowingCallable unnamed = () -> Transition.of(SampleState.WORKING, null, Actor.WORKER, SampleState.REVIEW);

		assertThatThrownBy(unnamed).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-006")
	@DisplayName("actor 없는 전이는 만들 수 없다")
	void actor_는_필수다() {
		ThrowingCallable anonymous = () -> Transition.of(SampleState.WORKING, "워커 완료", null, SampleState.REVIEW);

		assertThatThrownBy(anonymous).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("job-053")
	@DisplayName("완료 사건을 붙인 전이는 상품이 정한 완료 지점을 싣는다")
	void 완료_사건을_붙인_전이는_완료_지점을_싣는다() {
		Transition transition = Transition.of(SampleState.WORKING, "워커 완료", Actor.WORKER, SampleState.REVIEW)
			.withMilestone("REVIEW_READY");

		assertThat(transition.milestone()).contains("REVIEW_READY");
	}

	@Test
	@Verification("job-054")
	@DisplayName("완료 사건을 붙이지 않은 전이에는 완료 지점이 없다")
	void 완료_사건이_없는_전이() {
		Transition transition = Transition.of(SampleState.RECEIVED, "접수 확인", Actor.USER, SampleState.WORKING);

		assertThat(transition.milestone()).isEmpty();
	}

	@Test
	@Verification("job-055")
	@DisplayName("빈 완료 지점은 붙일 수 없다")
	void 빈_완료_지점은_붙일_수_없다() {
		Transition transition = Transition.of(SampleState.WORKING, "워커 완료", Actor.WORKER, SampleState.REVIEW);

		ThrowingCallable blank = () -> transition.withMilestone("");

		assertThatThrownBy(blank).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("워커 완료로 표시한 전이는 그 워커 단계를 싣고 가드는 늘리지 않는다")
	void 워커_완료로_표시한_전이() {
		Transition transition = Transition.of(SampleState.WORKING, "워커 완료", Actor.WORKER, SampleState.REVIEW)
			.completesStage(SampleChain.SampleStage.WORK);

		assertThat(transition.completedStage()).contains(SampleChain.SampleStage.WORK);
		assertThat(transition.guarded()).isFalse();
	}

	@Test
	@DisplayName("워커 완료로 표시하지 않은 전이에는 워커 단계가 없다")
	void 워커_완료가_아닌_전이() {
		Transition transition = Transition.of(SampleState.RECEIVED, "접수 확인", Actor.USER, SampleState.WORKING);

		assertThat(transition.completedStage()).isEmpty();
		assertThat(transition.guarded()).isFalse();
	}
}
