package kang20.ytcreator.domain.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.subtitle.SubtitleContextTest;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class SubtitleConcurrencyTest extends SubtitleContextTest {

	private static final int THREADS = 16;

	@Autowired
	private SubtitleService subtitleService;

	@Autowired
	private WorkResultService workResultService;

	@Test
	@DisplayName("동시 대본 통지가 몰려도 상태는 한 칸만 나아간다 — 전원이 현재 상태로 수렴한다")
	void 동시_대본_통지는_한_칸만_나아간다() throws InterruptedException {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);

		List<JobState> states = race(() -> workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT"));

		assertThat(states).hasSize(THREADS).containsOnly(SubtitleState.COMPLETED_SCRIPT);
		verify(completedListener, times(1)).on(any());
	}

	@Test
	@DisplayName("동시 확정이 몰려도 산출 의뢰는 한 번이다")
	void 동시_확정에도_의뢰는_한_번이다() throws InterruptedException {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();

		List<JobState> states = race(() -> subtitleService.confirm(owner, jobId));

		assertThat(states).containsOnly(SubtitleState.REQUEST_SUBTITLE);
		verify(workDispatcher, times(1)).dispatch(any(), any());
	}

	@Test
	@DisplayName("동시 자막 통지가 몰려도 완료는 한 번이고 전원이 수렴한다")
	void 동시_자막_통지에도_완료는_한_번이다() throws InterruptedException {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		List<JobState> states = race(() -> workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE"));

		assertThat(states).hasSize(THREADS).containsOnly(SubtitleState.COMPLETED_SUBTITLE);
		verify(entitlementUsagePort, times(1)).confirm(jobId);
		verify(completedListener, times(1)).on(any());
	}

	private List<JobState> race(Callable<JobState> event) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CyclicBarrier gate = new CyclicBarrier(THREADS);
		List<Future<JobState>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < THREADS; i++) {
				futures.add(pool.submit(() -> {
					awaitGate(gate);
					return event.call();
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		List<JobState> states = new ArrayList<>();
		for (Future<JobState> future : futures) {
			try {
				states.add(future.get());
			} catch (ExecutionException e) {
				fail("동시 이벤트가 예외로 끝났다", e.getCause());
			}
		}
		return states;
	}

	private static void awaitGate(CyclicBarrier gate) {
		try {
			gate.await();
		} catch (InterruptedException | BrokenBarrierException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}
}
