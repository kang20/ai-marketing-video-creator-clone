package kang20.ytcreator.domain.tts.model;

import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.Phase;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum TtsState implements JobState {
	NEW_VOICE(Phase.AWAITING_USER),
	COMPLETED_SCRIPT(Phase.SYSTEM_PROCESSING),
	COMPLETED_VOICE(Phase.COMPLETED),
	FAILURE(Phase.FAILED);

	private final Phase phase;

	@Override
	public Phase phase() {
		return phase;
	}
}
