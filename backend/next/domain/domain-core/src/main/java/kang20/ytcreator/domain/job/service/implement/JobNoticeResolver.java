package kang20.ytcreator.domain.job.service.implement;

import java.util.Optional;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.NoticeSpec;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.domain.job.service.JobChain;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class JobNoticeResolver {
	private final JobChains jobChains;

	public Optional<JobNotice> ofCompletion(Job job, Transition transition) {
		return resolve(job, transition.notice());
	}

	public Optional<JobNotice> ofFailure(Job job) {
		return resolve(job, specOf(job).failureNoticeOf(job.failure().getFault()));
	}

	public Optional<JobNotice> ofCurrentState(Job job) {
		if (job.failed()) {
			return ofFailure(job);
		}
		return resolve(job, specOf(job).arrivalNoticeOf(job.state()));
	}

	private Optional<JobNotice> resolve(Job job, Optional<NoticeSpec> noticeSpec) {
		JobChain chain = jobChains.of(job.product());
		try {
			return noticeSpec.map(spec -> spec.resolve(chain, job));
		} catch (RuntimeException e) {
			log.error("[job] 템플릿 변수 채우기 실패 — 알림 없이 낸다. jobId={}, product={}, state={}",
				job.id(), job.product(), job.state().name(), e);
			return Optional.empty();
		}
	}

	private ChainSpec specOf(Job job) {
		return jobChains.of(job.product()).spec();
	}
}
