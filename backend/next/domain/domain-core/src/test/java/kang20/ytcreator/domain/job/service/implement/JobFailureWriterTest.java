package kang20.ytcreator.domain.job.service.implement;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JobFailureWriterTest extends JobContextTest {

	@Autowired
	private JobFailureWriter jobFailureWriter;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-091")
	@DisplayName("충돌에서 진 재요청은 오류 없이 넘어간다 — 대상을 다시 읽고 가드를 다시 판정해 그사이 나아간 작업은 건드리지 않는다")
	void 재요청은_그사이_나아간_작업을_건드리지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, Duration.ofMinutes(31));
		advanceTo(saved, SampleState.REVIEW, Duration.ofMinutes(31));

		Optional<Job> redispatched = jobFailureWriter.redispatch(saved.getId(), SampleState.WORKING,
			SampleChain.WORKING_REDISPATCH);

		assertThat(redispatched).isEmpty();
		assertThat(reload(saved).getRedispatchCount()).isZero();
	}

	@Test
	@Verification("job-092")
	@DisplayName("재요청은 다시 읽은 작업이 더는 멈춰 있지 않으면 건드리지 않는다")
	void 재요청은_멈추지_않은_작업을_건드리지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, Duration.ofMinutes(5));

		Optional<Job> redispatched = jobFailureWriter.redispatch(saved.getId(), SampleState.WORKING,
			SampleChain.WORKING_REDISPATCH);

		assertThat(redispatched).isEmpty();
	}

	@Test
	@Verification("job-091")
	@DisplayName("충돌에서 진 마감은 오류 없이 넘어간다 — 대상을 다시 읽고 가드를 다시 판정해 그사이 나아간 작업은 건드리지 않는다")
	void 마감은_그사이_나아간_작업을_건드리지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, Duration.ofHours(3));
		advanceTo(saved, SampleState.REVIEW, Duration.ofHours(3));

		jobFailureWriter.close(saved.getId(), SampleState.WORKING, SampleChain.SYSTEM_DEADLINE);

		assertThat(reload(saved).getState()).isEqualTo(SampleState.REVIEW.name());
	}

	@Test
	@Verification("job-092")
	@DisplayName("마감은 다시 읽은 작업이 마감 시간을 넘기지 않았으면 건드리지 않는다")
	void 마감은_시간을_넘기지_않은_작업을_건드리지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, Duration.ofMinutes(30));

		jobFailureWriter.close(saved.getId(), SampleState.WORKING, SampleChain.SYSTEM_DEADLINE);

		assertThat(reload(saved).getState()).isEqualTo(SampleState.WORKING.name());
	}

	private void advanceTo(JobEntity saved, SampleState state, Duration idle) {
		JobEntity entity = reload(saved);
		entity.moveTo(state.name(), LocalDateTime.now().minus(idle));
		jobRepository.saveAndFlush(entity);
	}

	private JobEntity reload(JobEntity saved) {
		return jobRepository.findById(saved.getId()).orElseThrow();
	}
}
