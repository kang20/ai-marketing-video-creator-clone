package kang20.ytcreator.domain.job.model.chain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kang20.ytcreator.model.job.Fault;
import lombok.Builder;

@Builder(toBuilder = true)
public record ChainSpec(
	// 상품명 TODO : enum 으로 처리해야할까?
	String product,
	List<JobState> states,
	// 초기 상태
	JobState initialState,
	List<Transition> transitions,
	Map<JobState, RedispatchCriteria> redispatchCriteria,
	// 상태 별 마감 기한 기준
	Map<JobState, DeadlineCriteria> deadlineCriteria,
	// 이전이 수행된 작업에 대한 산출물의 응답값
	Map<JobState, List<LinkTarget>> linkTargets,
	Map<Fault, NoticeSpec> failureNotices
) {
	public ChainSpec {
		states = states == null ? List.of() : List.copyOf(states);
		transitions = transitions == null ? List.of() : List.copyOf(transitions);
		redispatchCriteria = redispatchCriteria == null ? Map.of() : Map.copyOf(redispatchCriteria);
		deadlineCriteria = deadlineCriteria == null ? Map.of() : Map.copyOf(deadlineCriteria);
		linkTargets = linkTargets == null ? Map.of() : Map.copyOf(linkTargets);
		failureNotices = failureNotices == null ? Map.of() : Map.copyOf(failureNotices);
	}

	public List<LinkTarget> linkTargetsOf(JobState state) {
		return linkTargets.getOrDefault(state, List.of());
	}

	public boolean hasWorkerStages() {
		return transitions.stream().anyMatch(transition -> transition.completedStage().isPresent());
	}

	public Optional<WorkerStage> stageRequestedIn(JobState state) {
		return transitions.stream()
			.filter(transition -> transition.from().equals(state))
			.flatMap(transition -> transition.completedStage().stream())
			.findFirst();
	}

	public Optional<Transition> completionTransitionOf(String stage) {
		return transitions.stream()
			.filter(transition -> transition.completedStage().map(WorkerStage::name).filter(stage::equals).isPresent())
			.findFirst();
	}

	public Optional<JobState> stateOf(String name) {
		return states.stream()
			.filter(state -> state.name().equals(name))
			.findFirst();
	}

	public JobState failureState() {
		return states.stream()
			.filter(state -> state.phase() == Phase.FAILED)
			.findFirst()
			.orElseThrow();
	}

	public Optional<NoticeSpec> arrivalNoticeOf(JobState state) {
		return transitions.stream()
			.filter(transition -> transition.to().equals(state))
			.flatMap(transition -> transition.notice().stream())
			.findFirst();
	}

	public Optional<NoticeSpec> failureNoticeOf(Fault fault) {
		return Optional.ofNullable(failureNotices.get(fault));
	}

	public List<JobState> noticeStates() {
		return states.stream()
			.filter(state -> state.phase() == Phase.FAILED
				? !failureNotices.isEmpty()
				: arrivalNoticeOf(state).isPresent())
			.toList();
	}

	public LocalDateTime deadlineAt(JobState state, LocalDateTime lastTransitionedAt) {
		DeadlineCriteria criteria = deadlineCriteria.get(state);
		return criteria == null ? null : lastTransitionedAt.plus(criteria.deadline());
	}

	public void validate() {
		require(product != null && !product.isBlank(), "체인에는 상품 이름이 있어야 한다");
		require(states.contains(initialState), product + " 시작 상태가 체인에 없다");
		require(!initialState.phase().terminal(), product + " 시작 상태는 완료 · 실패 상태일 수 없다");
		require(states.stream().filter(state -> state.phase() == Phase.FAILED).count() == 1,
			product + " 체인마다 실패 상태는 하나다");
		transitions.forEach(this::validate);
		require(transitions.stream().flatMap(transition -> transition.completedStage().stream())
			.map(WorkerStage::name).distinct().count()
			== transitions.stream().filter(transition -> transition.completedStage().isPresent()).count(),
			product + " 워커 단계마다 완료 전이는 하나다");
		redispatchCriteria.keySet().forEach(state -> requireNonTerminal(state, "재요청 기준"));
		deadlineCriteria.keySet().forEach(state -> requireNonTerminal(state, "마감 기준"));
	}

	private void validate(Transition transition) {
		require(states.contains(transition.from()) && states.contains(transition.to()),
			product + " 체인에 없는 상태로 이어진 전이다 — " + transition.event());
		require(!transition.from().phase().terminal(),
			product + " 완료 · 실패 상태를 떠나는 전이다 — " + transition.event());
		require(transition.to().phase() != Phase.FAILED,
			product + " 실패 상태로는 마감과 실패 예외만 들어간다 — " + transition.event());
		require(states.indexOf(transition.to()) > states.indexOf(transition.from()),
			product + " 체인은 앞으로만 나아간다 — " + transition.event());
		require(transition.notice().isEmpty() || transition.milestone().isPresent(),
			product + " 알림은 완료 사건을 붙인 전이에만 붙인다 — " + transition.event());
	}

	private void requireNonTerminal(JobState state, String criteria) {
		require(states.contains(state) && !state.phase().terminal(),
			product + " " + criteria + "은 체인의 열린 상태에만 둔다 — " + state.name());
	}

	private static void require(boolean condition, String message) {
		if (!condition) {
			throw new IllegalStateException(message);
		}
	}
}
