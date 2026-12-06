package kang20.ytcreator.domain.tts;

import java.time.Duration;
import java.time.LocalDateTime;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.domain.tts.service.TtsChain;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.storage.db.job.JobRepository;

public final class TtsFixture {

	private TtsFixture() {
	}

	public static JobEntity job(JobRepository repository, UserContext owner, TtsState state, Duration idle) {
		return repository.saveAndFlush(entity(owner, state, idle));
	}

	public static JobEntity confirmed(JobRepository repository, UserContext owner, String options, Duration idle) {
		JobEntity job = entity(owner, TtsState.COMPLETED_SCRIPT, idle);
		job.recordOptions(options);
		return repository.saveAndFlush(job);
	}

	public static JobEntity failed(JobRepository repository, UserContext owner, FailureException failure, Duration idle) {
		JobEntity job = entity(owner, TtsState.COMPLETED_SCRIPT, idle);
		job.fail(TtsState.FAILURE.name(), failure, job.getLastTransitionedAt());
		return repository.saveAndFlush(job);
	}

	private static JobEntity entity(UserContext owner, TtsState state, Duration idle) {
		return new JobEntity(owner.userId(), TtsChain.PRODUCT, state.name(), LocalDateTime.now().minus(idle));
	}
}
