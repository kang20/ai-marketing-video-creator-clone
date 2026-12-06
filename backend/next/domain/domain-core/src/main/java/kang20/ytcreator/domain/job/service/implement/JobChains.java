package kang20.ytcreator.domain.job.service.implement;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.WorkOptions;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.storage.db.job.JobEntity;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
public class JobChains {
	private final Map<String, JobChain> chains;

	public JobChains(ObjectProvider<JobChain> chains) {
		this.chains = chains.stream()
			.map(JobChains::validated)
			.collect(Collectors.toMap(chain -> chain.spec().product(), Function.identity()));
	}

	public JobChain of(String product) {
		JobChain chain = chains.get(product);
		if (chain == null) {
			throw new IllegalArgumentException(product + " 상품의 체인이 없다");
		}
		return chain;
	}

	public Collection<JobChain> all() {
		return chains.values();
	}

	public Job toJob(JobEntity entity) {
		ChainSpec spec = of(entity.getProduct()).spec();
		JobState state = spec.stateOf(entity.getState())
			.orElseThrow(() -> new IllegalStateException(
				spec.product() + " 체인에 없는 상태로 저장된 작업이다. jobId=" + entity.getId()));
		return new Job(entity.getId(), entity.getUserId(), entity.getProduct(), state, entity.getLastTransitionedAt(),
			entity.getRedispatchCount(), entity.getFailureException(), entity.getCreatedAt(),
			spec.deadlineAt(state, entity.getLastTransitionedAt()), entity.getStageRequestedAt(),
			entity.getOptions() == null ? null : new WorkOptions(entity.getOptions()));
	}

	private static JobChain validated(JobChain chain) {
		chain.spec().validate();
		return chain;
	}
}
