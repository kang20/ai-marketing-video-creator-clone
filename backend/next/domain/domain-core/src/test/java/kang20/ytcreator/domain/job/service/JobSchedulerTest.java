package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;
import kang20.ytcreator.domain.job.service.implement.JobReader;
import kang20.ytcreator.domain.job.service.implement.JobFollowUps;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.job.service.implement.JobFailureWriter;

class JobSchedulerTest {

	private final JobChains jobChains = mock();

	private final JobReader jobReader = mock();

	private final JobFailureWriter jobFailureWriter = mock();

	private final JobFollowUps jobFollowUps = mock();

	private final SampleChain chain = new SampleChain();

	private final JobScheduler scheduler =
		new JobScheduler(jobChains, jobReader, jobFailureWriter, mock(JobTransitionService.class), jobFollowUps);

	@BeforeEach
	void candidates() {
		LocalDateTime stalledAt = LocalDateTime.now().minusHours(3);
		when(jobChains.all()).thenReturn(List.of(chain));
		when(jobReader.idleLongerThan(eq(SampleChain.PRODUCT), eq(SampleState.WORKING), any(), any()))
			.thenReturn(List.of(new Job(17L, 42L, SampleChain.PRODUCT, SampleState.WORKING,
				stalledAt, 0, null, stalledAt, null, null, null)));
	}

	@Test
	@Verification("job-035")
	@DisplayName("스케줄러는 10분마다 재요청 대상을 확인한다 — 확인 주기는 상품과 상관없이 job 이 정한다")
	void 재요청_확인은_10분마다다() throws Exception {
		Scheduled scheduled = scheduledOf("redispatchStalled");

		assertThat(scheduled).extracting(Scheduled::fixedDelay, Scheduled::timeUnit).containsExactly(10L, TimeUnit.MINUTES);
	}

	@Test
	@Verification("job-044")
	@DisplayName("스케줄러는 10분마다 마감 대상을 확인한다 — 확인 주기는 상품과 상관없이 job 이 정한다")
	void 마감_확인은_10분마다다() throws Exception {
		Scheduled scheduled = scheduledOf("closeOverdue");

		assertThat(scheduled).extracting(Scheduled::fixedDelay, Scheduled::timeUnit).containsExactly(10L, TimeUnit.MINUTES);
	}

	@Test
	@Verification("job-084")
	@DisplayName("재요청할 일이 없으면 후속 행위를 하지 않는다")
	void 재요청할_일이_없으면_후속_행위가_없다() {
		when(jobFailureWriter.redispatch(anyLong(), any(), any())).thenReturn(Optional.empty());

		scheduler.redispatchStalled();

		verify(jobFollowUps, never()).afterRedispatch(any());
	}

	private static Scheduled scheduledOf(String name) throws NoSuchMethodException {
		Method method = JobScheduler.class.getDeclaredMethod(name);
		return method.getAnnotation(Scheduled.class);
	}
}
