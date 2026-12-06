package kang20.ytcreator.domain.alarm.service;

import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.IntConsumer;
import kang20.ytcreator.domain.alarm.AlarmContextTest;
import kang20.ytcreator.domain.alarm.AlarmFixture;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.NoticeChain;
import kang20.ytcreator.domain.job.NoticeChain.NoticeState;
import kang20.ytcreator.domain.job.model.NoticedJob;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.service.JobNoticeService;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AlarmConcurrencyTest extends AlarmContextTest {

	private static final int THREADS = 8;

	private static final Long USER = 7L;

	@Autowired
	private AlarmDispatchService alarmDispatchService;

	@Autowired
	private JobNoticeService jobNoticeService;

	@Test
	@Verification("alarm-005")
	@DisplayName("동시에 같은 완료 통지가 둘 들어와도 발송은 한 번뿐이다 — UNIQUE 가 유일한 근거다")
	void 동시_통지에도_한_번만_보낸다() throws InterruptedException {
		Long jobId = AlarmFixture.newJobId();

		race(index -> alarmDispatchService.dispatch(jobId, USER, AlarmFixture.VIDEO_READY));

		verify(tossAlarmSender, times(1)).send(anyString(), any());
	}

	@Test
	@Verification("alarm-042")
	@DisplayName("보정과 사건이 같은 알림에 동시에 와도 발송은 한 번뿐이다")
	void 보정과_사건이_동시에_와도_한_번만_보낸다() throws InterruptedException {
		UserContext owner = JobFixture.newUser();
		JobEntity job = JobFixture.notice(jobRepository, owner, NoticeState.DRAFTED, Duration.ofMinutes(30));
		NoticedJob backfilled = backfillTarget();
		JobCompleted event = new JobCompleted(job.getId(), owner.userId(), NoticeChain.PRODUCT, "DRAFT_READY",
			backfilled.notice());

		race(index -> {
			if (index % 2 == 0) {
				alarmDispatchService.dispatch(backfilled.jobId(), backfilled.userId(), backfilled.notice());
				return;
			}
			alarmDispatchService.dispatch(event.jobId(), event.userId(), event.notice());
		});

		verify(tossAlarmSender, times(1)).send(anyString(), any());
	}

	private NoticedJob backfillTarget() {
		LocalDateTime now = LocalDateTime.now();
		return jobNoticeService.enteredBetween(now.minusHours(1), now.minusMinutes(10)).getFirst();
	}

	private static void race(IntConsumer attempt) throws InterruptedException {
		CyclicBarrier barrier = new CyclicBarrier(THREADS);
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		try {
			List<Future<?>> futures = new ArrayList<>();
			for (int i = 0; i < THREADS; i++) {
				int index = i;
				futures.add(pool.submit(() -> {
					barrier.await(10, TimeUnit.SECONDS);
					attempt.accept(index);
					return null;
				}));
			}
			for (Future<?> future : futures) {
				await(future);
			}
		} finally {
			pool.shutdownNow();
		}
	}

	private static void await(Future<?> future) throws InterruptedException {
		try {
			future.get(30, TimeUnit.SECONDS);
		} catch (ExecutionException | TimeoutException e) {
			fail(e);
		}
	}
}
