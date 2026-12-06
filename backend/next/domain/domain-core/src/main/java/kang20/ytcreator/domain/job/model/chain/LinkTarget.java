package kang20.ytcreator.domain.job.model.chain;

import java.util.Objects;

public record LinkTarget(String name, ArtifactAccess access) {
	public LinkTarget {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("산출물 이름은 비어 있을 수 없다");
		}
		Objects.requireNonNull(access);
	}

	public static LinkTarget readable(String name) {
		return new LinkTarget(name, ArtifactAccess.READ);
	}

	public static LinkTarget writable(String name) {
		return new LinkTarget(name, ArtifactAccess.WRITE);
	}

	public static LinkTarget editable(String name) {
		return new LinkTarget(name, ArtifactAccess.READ_WRITE);
	}
}
