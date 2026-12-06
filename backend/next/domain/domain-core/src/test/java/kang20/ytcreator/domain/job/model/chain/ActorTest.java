package kang20.ytcreator.domain.job.model.chain;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ActorTest {

	@Test
	@Verification("job-010")
	@DisplayName("actor 는 사용자 · 워커 · 스케줄러 셋이다")
	void actor_는_셋이다() {
		Actor[] actors = Actor.values();

		assertThat(actors).containsExactly(Actor.USER, Actor.WORKER, Actor.SCHEDULER);
	}
}
