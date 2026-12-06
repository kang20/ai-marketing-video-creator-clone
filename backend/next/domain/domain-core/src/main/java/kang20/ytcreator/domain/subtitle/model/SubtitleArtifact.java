package kang20.ytcreator.domain.subtitle.model;

import java.util.Locale;
import kang20.ytcreator.domain.job.model.chain.LinkTarget;

public enum SubtitleArtifact {
	SOURCE,
	SCRIPT,
	SUBTITLE,
	VIDEO;

	public String artifactName() {
		return name().toLowerCase(Locale.ROOT);
	}

	public LinkTarget readable() {
		return LinkTarget.readable(artifactName());
	}

	public LinkTarget writable() {
		return LinkTarget.writable(artifactName());
	}

	public LinkTarget editable() {
		return LinkTarget.editable(artifactName());
	}
}
