package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.TransitionResult;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class JobConcurrencyTest extends JobContextTest {

	private static final int THREADS = 16;

	private static final Duration TEN_MINUTES = Duration.ofMinutes(10);

	@Autowired
	private JobTransitionService jobTransitionService;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-089")
	@DisplayName("같은 작업에 동시에 온 이벤트 중 상태를 바꾸는 것은 하나뿐이다")
	void 상태를_바꾸는_것은_하나뿐이다() throws InterruptedException {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.WORKING, TEN_MINUTES).getId();

		List<TransitionResult> results = race(jobId, SampleChain.WORK_DONE);

		assertThat(results).filteredOn(TransitionResult::advanced).hasSize(1);
	}

	@Test
	@Verification("job-090")
	@DisplayName("충돌에서 진 이벤트는 오류 없이 다시 읽은 현재 상태로 답한다")
	void 진_이벤트는_현재_상태로_답한다() throws InterruptedException {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.WORKING, TEN_MINUTES).getId();

		List<TransitionResult> results = race(jobId, SampleChain.WORK_DONE);

		assertThat(results).hasSize(THREADS).allSatisfy(result ->
			assertThat(result.job().state()).isEqualTo(SampleState.REVIEW));
	}

	@Test
	@Verification("job-058")
	@DisplayName("동시에 온 같은 이벤트에도 완료 사건은 한 번만 낸다")
	void 완료_사건은_한_번만_낸다() throws InterruptedException {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.WORKING, TEN_MINUTES).getId();

		race(jobId, SampleChain.WORK_DONE);

		verify(completedListener, times(1)).on(any());
	}

	@Test
	@Verification("job-050")
	@DisplayName("같은 작업의 이용은 동시 완료에도 한 번만 확정된다")
	void 이용은_한_번만_확정된다() throws InterruptedException {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, TEN_MINUTES).getId();

		race(jobId, SampleChain.APPROVE);

		verify(entitlementUsagePort, times(1)).confirm(anyLong());
	}

	private List<TransitionResult> race(Long jobId, Transition transition) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CyclicBarrier gate = new CyclicBarrier(THREADS);
		List<Future<TransitionResult>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < THREADS; i++) {
				futures.add(pool.submit(() -> {
					awaitGate(gate);
					return jobTransitionService.fire(jobId, transition);
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		List<TransitionResult> results = new ArrayList<>();
		for (Future<TransitionResult> future : futures) {
			try {
				results.add(future.get());
			} catch (ExecutionException e) {
				fail("동시 이벤트가 예외로 끝났다", e.getCause());
			}
		}
		return results;
	}

	private static void awaitGate(CyclicBarrier gate) {
		try {
			gate.await(30, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		} catch (BrokenBarrierException | TimeoutException e) {
			throw new IllegalStateException(e);
		}
	}
}
