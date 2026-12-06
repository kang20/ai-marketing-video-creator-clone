package kang20.ytcreator.domain.tts.model;

import java.util.List;
import kang20.ytcreator.domain.job.model.chain.WorkerStage;

public enum TtsWorkerStage implements WorkerStage {
	VOICE(List.of(TtsArtifact.SCRIPT, TtsArtifact.SOURCE), List.of(TtsArtifact.SUBTITLE, TtsArtifact.VIDEO));

	private final List<String> inputs;

	private final List<String> outputs;

	TtsWorkerStage(List<TtsArtifact> inputs, List<TtsArtifact> outputs) {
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

	private static List<String> names(List<TtsArtifact> artifacts) {
		return artifacts.stream().map(TtsArtifact::artifactName).toList();
	}
}
