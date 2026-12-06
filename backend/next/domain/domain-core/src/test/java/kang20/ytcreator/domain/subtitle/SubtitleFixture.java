package kang20.ytcreator.domain.subtitle;

import java.time.Duration;
import java.time.LocalDateTime;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.storage.db.job.JobRepository;

public final class SubtitleFixture {

	private SubtitleFixture() {
	}

	public static JobEntity job(JobRepository repository, UserContext owner, SubtitleState state, Duration idle) {
		return repository.saveAndFlush(entity(owner, state, idle));
	}

	public static JobEntity redispatched(JobRepository repository, UserContext owner, SubtitleState state, int times,
			Duration idle) {
		JobEntity job = entity(owner, state, idle);
		for (int i = 0; i < times; i++) {
			job.redispatch(job.getLastTransitionedAt());
		}
		return repository.saveAndFlush(job);
	}

	public static JobEntity failed(JobRepository repository, UserContext owner, FailureException failure, Duration idle) {
		JobEntity job = entity(owner, SubtitleState.REQUEST_SCRIPT, idle);
		job.fail(SubtitleState.FAILURE.name(), failure, job.getLastTransitionedAt());
		return repository.saveAndFlush(job);
	}

	private static JobEntity entity(UserContext owner, SubtitleState state, Duration idle) {
		return new JobEntity(owner.userId(), SubtitleChain.PRODUCT, state.name(), LocalDateTime.now().minus(idle));
	}
}
