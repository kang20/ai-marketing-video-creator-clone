package kang20.ytcreator.domain.job.service.implement;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.TransitionResult;
import kang20.ytcreator.domain.job.model.WorkOptions;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.service.EntitlementUsagePort;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.storage.db.job.JobRepository;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JobWriter {
	private final JobRepository jobRepository;
	private final JobChains jobChains;
	private final EntitlementUsagePort entitlementUsagePort;

	@Transactional
	public Job open(Long userId, JobChain chain) {
		LocalDateTime now = LocalDateTime.now();
		var opened = new JobEntity(userId, chain.spec().product(), chain.spec().initialState().name(), now);
		stampStageRequest(opened, chain, chain.spec().initialState(), now);
		var entity = jobRepository.saveAndFlush(opened);

		Job job = jobChains.toJob(entity);

		entitlementUsagePort.reserve(userId, job.usageKey());
		return job;
	}

	@Transactional
	public TransitionResult transit(Long jobId, Transition transition) {
		return apply(findEntity(jobId), transition, null);
	}

	@Transactional
	public TransitionResult transit(Long userId, Long jobId, Transition transition, WorkOptions options) {
		var jobEntity = jobRepository.findWithLockByIdAndUserId(jobId, userId)
			.orElseThrow(() -> new CoreException(ErrorType.JOB_NOT_FOUND));

		return apply(jobEntity, transition, options);
	}

	private TransitionResult apply(JobEntity jobEntity, Transition transition, WorkOptions options) {
		var chain = jobChains.of(jobEntity.getProduct());

		if (notInChain(transition, chain)) {
			throw new IllegalArgumentException(chain.spec().product() + " 체인에 없는 전이다 — " + transition.event());
		}
		if (notAtDeparture(jobEntity, transition)) { // NOTE : 이미 지나간 상태일 때
			return TransitionResult.unchanged(jobChains.toJob(jobEntity));
		}

		LocalDateTime now = LocalDateTime.now();
		jobEntity.moveTo(transition.to().name(), now);
		stampStageRequest(jobEntity, chain, transition.to(), now);
		if (options != null) {
			jobEntity.recordOptions(options.json());
		}
		Job job = jobChains.toJob(jobEntity); // NOTE : 전이

		if (job.phase() == Phase.COMPLETED) { // NOTE : 완료 단계일때
			entitlementUsagePort.confirm(job.usageKey());
		}

		transition.accompany(chain, job);
		return TransitionResult.advanced(job);
	}

	private static void stampStageRequest(JobEntity entity, JobChain chain, JobState state, LocalDateTime now) {
		if (chain.spec().stageRequestedIn(state).isPresent()) {
			entity.requestStage(now);
		}
	}

	private static boolean notAtDeparture(JobEntity entity, Transition transition) {
		return !entity.getState().equals(transition.from().name());
	}

	private static boolean notInChain(Transition transition, JobChain chain) {
		return !chain.spec().transitions().contains(transition);
	}

	private JobEntity findEntity(Long jobId) {
		return jobRepository.findWithLockById(jobId)
			.orElseThrow(() -> new CoreException(ErrorType.JOB_NOT_FOUND));
	}
}
