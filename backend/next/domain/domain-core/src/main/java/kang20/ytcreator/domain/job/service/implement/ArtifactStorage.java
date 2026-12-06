package kang20.ytcreator.domain.job.service.implement;

import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.storage.object.ObjectAccess;
import kang20.ytcreator.storage.object.ObjectStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ArtifactStorage {
	private final ObjectStore objectStore;

	public String locationOf(Long jobId, String artifact) {
		return "jobs/" + jobId + "/" + artifact;
	}

	public String signedUrl(String location, ArtifactAccess access) {
		return objectStore.signedUrl(location, objectAccess(access));
	}

	public boolean exists(String location) {
		return objectStore.exists(location);
	}

	private static ObjectAccess objectAccess(ArtifactAccess access) {
		return switch (access) {
			case READ -> ObjectAccess.READ;
			case WRITE -> ObjectAccess.WRITE;
			case READ_WRITE -> ObjectAccess.READ_WRITE;
		};
	}
}
