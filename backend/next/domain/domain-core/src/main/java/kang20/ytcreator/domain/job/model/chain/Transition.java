package kang20.ytcreator.domain.job.model.chain;

import static java.util.Objects.requireNonNull;

import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.model.job.Notice;

/**
 * 체인 표의 한 줄 — 출발 상태에서 이벤트(actor)가 일어나면 가드를 확인하고 도착 상태로 옮기며 행위를 하는 상품 전이.
 * <p>
 * 상품은 전이를 상수로 정의해 {@code JobChain#transitions()} 에 등록하고,
 * {@code JobTransitionService#fire} 에 넘겨 일으킨다. 체인에 없는 전이는 일으킬 수 없다.
 * <ul>
 *   <li>같은 상태에 머무는 전이는 만들 수 없다 — 제자리 전이는 공통 전이인 재요청뿐이다</li>
 *   <li>되돌아가는 전이 · 완료 · 실패 상태를 떠나는 전이 · 실패 상태로 들어가는 전이는 체인 조립 때 거부된다</li>
 *   <li>{@link #withMilestone(String)} 으로 완료 지점을 붙이면 전이가 확정된 뒤 완료 사건을 낸다</li>
 *   <li>가드 · 동반 행위 · 후속 행위는 체인의 메서드로 붙이고, 부르는 순서는 job 이 정한다</li>
 * </ul>
 */
public record Transition(
	JobState from,
	String event,
	Actor actor,
	JobState to,
	String completionMilestone,
	BiPredicate<Object, Job> guard,
	BiConsumer<Object, Job> accompanyAction,
	BiConsumer<Object, Job> followUpAction,
	WorkerStage stage,
	NoticeSpec noticeSpec
) {
	public Transition {
		requireNonNull(from);
		requireNonNull(actor);
		requireNonNull(to);
		requireText(event, "전이에는 이벤트 이름이 있어야 한다");
		if (completionMilestone != null) {
			requireText(completionMilestone, "완료 지점은 비어 있을 수 없다");
		}
		if (from.equals(to)) {
			throw new IllegalArgumentException("같은 상태에 머무는 전이는 재요청뿐이다");
		}
	}

	public static Transition of(JobState from, String event, Actor actor, JobState to) {
		return new Transition(from, event, actor, to, null, null, null, null, null, null);
	}

	public Transition withMilestone(String milestone) {
		return new Transition(from, event, actor, to, requireNonNull(milestone), guard, accompanyAction, followUpAction,
			stage, noticeSpec);
	}

	@SuppressWarnings("unchecked")
	public <C> Transition guardedBy(BiPredicate<C, Job> guard) {
		return new Transition(from, event, actor, to, completionMilestone,
			(BiPredicate<Object, Job>) requireNonNull(guard), accompanyAction, followUpAction, stage, noticeSpec);
	}

	@SuppressWarnings("unchecked")
	public <C> Transition accompaniedBy(BiConsumer<C, Job> action) {
		return new Transition(from, event, actor, to, completionMilestone,
			guard, (BiConsumer<Object, Job>) requireNonNull(action), followUpAction, stage, noticeSpec);
	}

	@SuppressWarnings("unchecked")
	public <C> Transition followedBy(BiConsumer<C, Job> action) {
		return new Transition(from, event, actor, to, completionMilestone,
			guard, accompanyAction, (BiConsumer<Object, Job>) requireNonNull(action), stage, noticeSpec);
	}

	public Transition completesStage(WorkerStage stage) {
		return new Transition(from, event, actor, to, completionMilestone,
			guard, accompanyAction, followUpAction, requireNonNull(stage), noticeSpec);
	}

	public Transition notifying(Notice key) {
		return notifying(NoticeSpec.of(key));
	}

	public <C> Transition notifying(Notice key, BiFunction<C, Job, Map<String, String>> variables) {
		return notifying(NoticeSpec.of(key, variables));
	}

	private Transition notifying(NoticeSpec noticeSpec) {
		return new Transition(from, event, actor, to, completionMilestone,
			guard, accompanyAction, followUpAction, stage, noticeSpec);
	}

	public Optional<String> milestone() {
		return Optional.ofNullable(completionMilestone);
	}

	public Optional<WorkerStage> completedStage() {
		return Optional.ofNullable(stage);
	}

	public Optional<NoticeSpec> notice() {
		return Optional.ofNullable(noticeSpec);
	}

	public boolean guarded() {
		return guard != null;
	}

	public boolean passes(Object chain, Job job) {
		return guard == null || guard.test(chain, job);
	}

	public void accompany(Object chain, Job job) {
		if (accompanyAction != null) {
			accompanyAction.accept(chain, job);
		}
	}

	public void followUp(Object chain, Job job) {
		if (followUpAction != null) {
			followUpAction.accept(chain, job);
		}
	}

	private static void requireText(String value, String message) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(message);
		}
	}
}
