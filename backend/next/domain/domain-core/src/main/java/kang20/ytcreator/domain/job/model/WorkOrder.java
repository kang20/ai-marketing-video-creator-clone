package kang20.ytcreator.domain.job.model;

import static java.util.Objects.requireNonNull;

import java.util.List;
import kang20.ytcreator.domain.job.model.chain.WorkerStage;

public record WorkOrder(Long jobId, WorkerStage stage, List<String> inputs, List<String> outputs, WorkOptions options) {
	public WorkOrder {
		requireNonNull(jobId);
		requireNonNull(stage);
		inputs = List.copyOf(inputs);
		outputs = List.copyOf(outputs);
	}
}
