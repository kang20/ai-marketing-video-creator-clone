package kang20.ytcreator.domain.job.service;

import java.util.Optional;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.job.service.implement.JobFailureWriter;
import kang20.ytcreator.domain.job.service.implement.JobFollowUps;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// 워커로 인한 이벤트 처리의 진입점
@Service
@RequiredArgsConstructor
public class WorkResultService {
	private final JobChains jobChains;
	private final JobTransitionService jobTransitionService;
	private final JobFailureWriter jobFailureWriter;
	private final JobFollowUps jobFollowUps;

	public JobState done(String product, Long jobId, String stage) {
		return jobTransitionService.fire(jobId, completionTransitionOf(product, stage)).job().state();
	}

	public boolean failed(String product, Long jobId, String stage) {
		Optional<Job> failedJob = jobFailureWriter.failWork(jobId, completionTransitionOf(product, stage).from());

		failedJob.ifPresent(jobFollowUps::afterFailure);

		return failedJob.isPresent();
	}

	private Transition completionTransitionOf(String product, String stage) {
		return jobChains.of(product).spec().completionTransitionOf(stage)
			.orElseThrow(() -> new IllegalArgumentException(product + " 체인에 없는 워커 단계다 — " + stage));
	}
}
