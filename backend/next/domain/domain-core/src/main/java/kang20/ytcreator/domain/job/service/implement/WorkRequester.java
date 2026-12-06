package kang20.ytcreator.domain.job.service.implement;

import java.util.List;
import java.util.Optional;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.WorkerStage;
import kang20.ytcreator.domain.job.service.WorkDispatcher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WorkRequester {
	private final ArtifactStorage artifactStorage;
	private final WorkDispatcher workDispatcher;

	public Optional<WorkerStage> request(ChainSpec spec, Job job) {
		Optional<WorkerStage> stage = spec.stageRequestedIn(job.state());
		stage.ifPresent(requested -> workDispatcher.dispatch(spec.product(), new WorkOrder(job.id(), requested,
			locationsOf(job, requested.inputs()), locationsOf(job, requested.outputs()), job.options())));
		return stage;
	}

	private List<String> locationsOf(Job job, List<String> artifacts) {
		return artifacts.stream().map(artifact -> locationOf(job, artifact)).toList();
	}

	private String locationOf(Job job, String artifact) {
		return artifactStorage.locationOf(job.id(), artifact);
	}
}
