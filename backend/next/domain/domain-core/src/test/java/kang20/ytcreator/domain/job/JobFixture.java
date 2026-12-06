package kang20.ytcreator.domain.job;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.storage.db.job.JobRepository;

public final class JobFixture {

	private static final AtomicLong USER_SEQ = new AtomicLong(7000L);

	private JobFixture() {
	}

	public static UserContext newUser() {
		return new UserContext(USER_SEQ.incrementAndGet());
	}

	public static JobEntity sample(JobRepository repository, UserContext owner, JobState state, Duration idle) {
		return save(repository, owner, SampleChain.PRODUCT, state, idle);
	}

	public static JobEntity plain(JobRepository repository, UserContext owner, JobState state, Duration idle) {
		return save(repository, owner, PlainChain.PRODUCT, state, idle);
	}

	public static JobEntity notice(JobRepository repository, UserContext owner, JobState state, Duration idle) {
		return save(repository, owner, NoticeChain.PRODUCT, state, idle);
	}

	public static JobEntity noticeFailed(JobRepository repository, UserContext owner, FailureException failure,
			Duration idle) {
		LocalDateTime at = LocalDateTime.now().minus(idle);
		JobEntity job =
			new JobEntity(owner.userId(), NoticeChain.PRODUCT, NoticeChain.NoticeState.OPENED.name(), at);
		job.fail(NoticeChain.NoticeState.CLOSED.name(), failure, at);
		return repository.saveAndFlush(job);
	}

	public static JobEntity redispatched(JobRepository repository, UserContext owner, int times, Duration idle) {
		LocalDateTime at = LocalDateTime.now().minus(idle);
		JobEntity job = new JobEntity(owner.userId(), SampleChain.PRODUCT, SampleChain.SampleState.WORKING.name(), at);
		for (int i = 0; i < times; i++) {
			job.redispatch(at);
		}
		return repository.saveAndFlush(job);
	}

	public static JobEntity failed(JobRepository repository, UserContext owner, FailureException failure, Duration idle) {
		LocalDateTime at = LocalDateTime.now().minus(idle);
		JobEntity job = new JobEntity(owner.userId(), SampleChain.PRODUCT, SampleChain.SampleState.WORKING.name(), at);
		job.fail(SampleChain.SampleState.FAILED.name(), failure, at);
		return repository.saveAndFlush(job);
	}

	public static JobEntity sampleRequested(JobRepository repository, UserContext owner, Duration requestedAgo) {
		LocalDateTime at = LocalDateTime.now().minus(requestedAgo);
		JobEntity job = new JobEntity(owner.userId(), SampleChain.PRODUCT, SampleChain.SampleState.WORKING.name(), at);
		job.requestStage(at);
		return repository.saveAndFlush(job);
	}

	public static JobEntity sampleWithOptions(JobRepository repository, UserContext owner, JobState state,
			String options, Duration idle) {
		JobEntity job = new JobEntity(owner.userId(), SampleChain.PRODUCT, state.name(), LocalDateTime.now().minus(idle));
		job.recordOptions(options);
		return repository.saveAndFlush(job);
	}

	private static JobEntity save(JobRepository repository, UserContext owner, String product, JobState state,
			Duration idle) {
		return repository.saveAndFlush(
			new JobEntity(owner.userId(), product, state.name(), LocalDateTime.now().minus(idle)));
	}
}
