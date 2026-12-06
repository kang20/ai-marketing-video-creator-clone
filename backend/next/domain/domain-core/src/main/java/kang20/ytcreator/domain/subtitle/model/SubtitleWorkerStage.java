package kang20.ytcreator.domain.subtitle.model;

import java.util.List;
import kang20.ytcreator.domain.job.model.chain.WorkerStage;

public enum SubtitleWorkerStage implements WorkerStage {
	SCRIPT(List.of(SubtitleArtifact.SOURCE), List.of(SubtitleArtifact.SCRIPT)),
	SUBTITLE(List.of(SubtitleArtifact.SCRIPT, SubtitleArtifact.SOURCE),
		List.of(SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO));

	private final List<String> inputs;

	private final List<String> outputs;

	SubtitleWorkerStage(List<SubtitleArtifact> inputs, List<SubtitleArtifact> outputs) {
		this.inputs = names(inputs);
		this.outputs = names(outputs);
	}

	@Override
	public List<String> inputs() {
		return inputs;
	}

	@Override
	public List<String> outputs() {
		return outputs;
	}

	private static List<String> names(List<SubtitleArtifact> artifacts) {
		return artifacts.stream().map(SubtitleArtifact::artifactName).toList();
	}
}
