package kang20.ytcreator.domain.job.service.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import kang20.ytcreator.domain.job.NoticeChain;
import kang20.ytcreator.domain.job.PlainChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.Actor;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.DeadlineCriteria;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.NoticeSpec;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.domain.job.model.chain.RedispatchCriteria;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class JobChainsTest {

	private static final RedispatchCriteria REDISPATCH = new RedispatchCriteria(Duration.ofMinutes(30), 2);

	private static final DeadlineCriteria DEADLINE =
		new DeadlineCriteria(Duration.ofHours(2), FailureException.PROCESSING_TIMEOUT);

	@RequiredArgsConstructor
	private enum OutsideState implements JobState {
		STRAY(Phase.SYSTEM_PROCESSING),
		ALSO_FAILED(Phase.FAILED);

		private final Phase phase;

		@Override
		public Phase phase() {
			return phase;
		}
	}

	@Test
	@Verification("job-002")
	@DisplayName("상품의 체인은 상품 이름으로 찾는다")
	void 체인은_상품_이름으로_찾는다() {
		JobChains chains = chainsOf(new SampleChain(), new PlainChain());

		JobChain chain = chains.of(PlainChain.PRODUCT);

		assertThat(chain.spec().product()).isEqualTo(PlainChain.PRODUCT);
	}

	@Test
	@Verification("job-002")
	@DisplayName("상품마다 다른 체인이 함께 선다 — 체인은 상품마다 따로 커스텀한다")
	void 상품마다_다른_체인이_함께_선다() {
		JobChains chains = chainsOf(new SampleChain(), new PlainChain());

		assertThat(chains.all()).extracting(chain -> chain.spec().product())
			.containsExactlyInAnyOrder(SampleChain.PRODUCT, PlainChain.PRODUCT);
	}

	@Test
	@Verification("job-004")
	@DisplayName("모르는 상품의 체인은 찾을 수 없다")
	void 모르는_상품의_체인은_찾을_수_없다() {
		JobChains chains = chainsOf(new SampleChain());

		ThrowingCallable unknown = () -> chains.of("UNKNOWN");

		assertThatThrownBy(unknown).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-077")
	@DisplayName("체인이 하나도 없어도 조립된다 — 상품이 없어도 job 은 선다")
	void 체인이_없어도_조립된다() {
		JobChains chains = chainsOf();

		assertThat(chains.all()).isEmpty();
	}

	@Test
	@Verification("job-004")
	@DisplayName("같은 상품의 체인이 둘이면 조립에 실패한다")
	void 같은_상품의_체인이_둘이면_조립에_실패한다() {
		ThrowingCallable assemble = () -> chainsOf(new SampleChain(), new SampleChain());

		assertThatThrownBy(assemble).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("job-004")
	@DisplayName("상품 이름이 빈 체인은 조립에 실패한다")
	void 상품_이름이_빈_체인은_조립에_실패한다() {
		JobChain unnamed = chainWith(spec -> spec.product(" "));

		assertAssemblyFails(unnamed, "상품 이름");
	}

	@Test
	@Verification("job-004")
	@DisplayName("상품 이름이 없는 체인은 조립에 실패한다")
	void 상품_이름이_없는_체인은_조립에_실패한다() {
		JobChain unnamed = chainWith(spec -> spec.product(null));

		assertAssemblyFails(unnamed, "상품 이름");
	}

	@Test
	@Verification("job-023")
	@DisplayName("시작 상태가 체인에 없으면 조립에 실패한다")
	void 시작_상태가_체인에_없으면_조립에_실패한다() {
		JobChain chain = chainWith(spec -> spec.initialState(OutsideState.STRAY));

		assertAssemblyFails(chain, "시작 상태가 체인에 없다");
	}

	@Test
	@Verification("job-023")
	@DisplayName("시작 상태가 완료 · 실패 상태면 조립에 실패한다")
	void 시작_상태는_닫힌_상태일_수_없다() {
		JobChain chain = chainWith(spec -> spec.initialState(SampleState.DONE));

		assertAssemblyFails(chain, "시작 상태는 완료 · 실패 상태일 수 없다");
	}

	@Test
	@Verification("job-041")
	@DisplayName("실패 상태가 없는 체인은 조립에 실패한다 — 체인마다 실패 상태는 하나다")
	void 실패_상태가_없으면_조립에_실패한다() {
		JobChain chain = chainWith(spec -> spec.states(List.of(SampleState.RECEIVED, SampleState.WORKING, SampleState.REVIEW, SampleState.DONE)));

		assertAssemblyFails(chain, "실패 상태는 하나다");
	}

	@Test
	@Verification("job-041")
	@DisplayName("실패 상태가 둘인 체인은 조립에 실패한다 — 체인마다 실패 상태는 하나다")
	void 실패_상태가_둘이면_조립에_실패한다() {
		List<JobState> states = new ArrayList<>(List.of(SampleState.values()));
		states.add(OutsideState.ALSO_FAILED);
		JobChain chain = chainWith(spec -> spec.states(states));

		assertAssemblyFails(chain, "실패 상태는 하나다");
	}

	@Test
	@Verification("job-007")
	@DisplayName("되돌아가는 전이를 둔 체인은 조립에 실패한다 — 체인은 앞으로만 나아간다")
	void 되돌아가는_전이는_조립에_실패한다() {
		JobChain chain = withTransition(Transition.of(SampleState.REVIEW, "다시 작업", Actor.USER, SampleState.WORKING));

		assertAssemblyFails(chain, "앞으로만 나아간다");
	}

	@Test
	@Verification("job-008")
	@DisplayName("체인에 없는 상태에서 떠나는 전이는 조립에 실패한다")
	void 체인에_없는_상태에서_떠나는_전이는_조립에_실패한다() {
		JobChain chain = withTransition(Transition.of(OutsideState.STRAY, "합류", Actor.WORKER, SampleState.REVIEW));

		assertAssemblyFails(chain, "체인에 없는 상태로 이어진 전이");
	}

	@Test
	@Verification("job-008")
	@DisplayName("체인에 없는 상태로 가는 전이는 조립에 실패한다")
	void 체인에_없는_상태로_가는_전이는_조립에_실패한다() {
		JobChain chain = withTransition(Transition.of(SampleState.WORKING, "이탈", Actor.WORKER, OutsideState.STRAY));

		assertAssemblyFails(chain, "체인에 없는 상태로 이어진 전이");
	}

	@Test
	@Verification("job-008")
	@DisplayName("완료 상태를 떠나는 전이는 조립에 실패한다 — 완료 · 실패는 닫힌 상태다")
	void 완료_상태를_떠나는_전이는_조립에_실패한다() {
		JobChain chain = withTransition(Transition.of(SampleState.DONE, "재개", Actor.USER, SampleState.FAILED));

		assertAssemblyFails(chain, "완료 · 실패 상태를 떠나는 전이");
	}

	@Test
	@Verification("job-041")
	@DisplayName("실패 상태로 들어가는 상품 전이는 조립에 실패한다 — 실패 상태에는 마감과 실패 예외만 들어간다")
	void 실패_상태로_들어가는_상품_전이는_조립에_실패한다() {
		JobChain chain = withTransition(Transition.of(SampleState.WORKING, "포기", Actor.WORKER, SampleState.FAILED));

		assertAssemblyFails(chain, "실패 상태로는 마감과 실패 예외만 들어간다");
	}

	@Test
	@DisplayName("한 워커 단계에 완료 전이가 둘이면 조립에 실패한다")
	void 워커_단계의_완료_전이가_둘이면_조립에_실패한다() {
		Transition another = Transition.of(SampleState.REVIEW, "다시 완료", Actor.WORKER, SampleState.DONE)
			.completesStage(SampleChain.SampleStage.WORK);
		JobChain chain = chainWith(spec -> spec.transitions(List.of(SampleChain.START, SampleChain.WORK_DONE, another)));

		assertAssemblyFails(chain, "워커 단계마다 완료 전이는 하나다");
	}

	@Test
	@Verification("job-034")
	@DisplayName("완료 · 실패 상태에 재요청 기준을 두면 조립에 실패한다")
	void 닫힌_상태의_재요청_기준은_조립에_실패한다() {
		JobChain chain = chainWith(spec -> spec.redispatchCriteria(Map.of(SampleState.DONE, REDISPATCH)));

		assertAssemblyFails(chain, "재요청 기준");
	}

	@Test
	@Verification("job-034")
	@DisplayName("체인에 없는 상태에 재요청 기준을 두면 조립에 실패한다")
	void 체인에_없는_상태의_재요청_기준은_조립에_실패한다() {
		JobChain chain = chainWith(spec -> spec.redispatchCriteria(Map.of(OutsideState.STRAY, REDISPATCH)));

		assertAssemblyFails(chain, "재요청 기준");
	}

	@Test
	@Verification("job-043")
	@DisplayName("완료 · 실패 상태에 마감 기준을 두면 조립에 실패한다")
	void 닫힌_상태의_마감_기준은_조립에_실패한다() {
		JobChain chain = chainWith(spec -> spec.deadlineCriteria(Map.of(SampleState.FAILED, DEADLINE)));

		assertAssemblyFails(chain, "마감 기준");
	}

	@Test
	@Verification("job-042")
	@DisplayName("실패 상태는 체인에서 구간 종류가 실패인 상태다")
	void 실패_상태는_구간_종류가_실패인_상태다() {
		JobChains chains = chainsOf(new SampleChain(), new PlainChain());

		JobState failure = chains.of(PlainChain.PRODUCT).spec().failureState();

		assertThat(failure).isEqualTo(PlainChain.PlainState.BROKEN);
	}

	@Test
	@DisplayName("저장된 상태 이름을 그 상품 체인의 상태로 되돌린다")
	void 저장된_상태를_체인의_상태로_되돌린다() {
		JobChains chains = chainsOf(new SampleChain());
		JobEntity entity = new JobEntity(42L, SampleChain.PRODUCT, "REVIEW", LocalDateTime.now());

		Job job = chains.toJob(entity);

		assertThat(job.state()).isEqualTo(SampleState.REVIEW);
	}

	@Test
	@DisplayName("체인에 없는 상태로 저장된 작업은 읽지 못한다")
	void 체인에_없는_상태는_읽지_못한다() {
		JobChains chains = chainsOf(new SampleChain());
		JobEntity entity = new JobEntity(42L, SampleChain.PRODUCT, "VANISHED", LocalDateTime.now());

		ThrowingCallable read = () -> chains.toJob(entity);

		assertThatThrownBy(read).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("job-125")
	@DisplayName("완료 사건을 붙이지 않은 전이에 알림을 붙이면 조립에 실패한다")
	void 완료_사건_없는_전이의_알림은_조립에_실패한다() {
		JobChain chain = withTransition(Transition.of(SampleState.WORKING, "워커 완료", Actor.WORKER, SampleState.REVIEW)
			.notifying(Notice.SCRIPT_READY));

		assertAssemblyFails(chain, "알림은 완료 사건을 붙인 전이에만 붙인다");
	}

	@Test
	@Verification("job-127")
	@DisplayName("두 상품이 같은 알림 키를 정해도 조립된다")
	void 두_상품이_같은_알림_키를_정해도_조립된다() {
		JobChain sample = chainWith(spec ->
			spec.failureNotices(Map.of(Fault.SERVER_FAULT, NoticeSpec.of(Notice.JOB_FAILED))));

		JobChains chains = chainsOf(sample, new NoticeChain());

		assertThat(chains.all()).extracting(chain -> chain.spec().failureNoticeOf(Fault.SERVER_FAULT))
			.allSatisfy(notice -> assertThat(notice).map(NoticeSpec::key).contains(Notice.JOB_FAILED));
	}

	private static JobChain withTransition(Transition transition) {
		return chainWith(spec -> spec.transitions(List.of(SampleChain.START, transition)));
	}

	private static JobChain chainWith(UnaryOperator<ChainSpec.ChainSpecBuilder> change) {
		return new SampleChain() {
			@Override
			public ChainSpec spec() {
				return change.apply(super.spec().toBuilder()).build();
			}
		};
	}

	private static void assertAssemblyFails(JobChain chain, String reason) {
		ThrowingCallable assemble = () -> chainsOf(chain);

		assertThatThrownBy(assemble).isInstanceOf(IllegalStateException.class).hasMessageContaining(reason);
	}

	private static JobChains chainsOf(JobChain... chains) {
		ObjectProvider<JobChain> provider = mock();
		when(provider.stream()).thenReturn(Stream.of(chains));
		return new JobChains(provider);
	}
}
