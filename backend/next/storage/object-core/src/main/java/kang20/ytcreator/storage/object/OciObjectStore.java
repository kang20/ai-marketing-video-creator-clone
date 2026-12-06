package kang20.ytcreator.storage.object;

import com.oracle.bmc.model.BmcException;
import com.oracle.bmc.objectstorage.ObjectStorage;
import com.oracle.bmc.objectstorage.model.CreatePreauthenticatedRequestDetails;
import com.oracle.bmc.objectstorage.model.CreatePreauthenticatedRequestDetails.AccessType;
import com.oracle.bmc.objectstorage.requests.CreatePreauthenticatedRequestRequest;
import com.oracle.bmc.objectstorage.requests.HeadObjectRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class OciObjectStore implements ObjectStore {
	private static final int NOT_FOUND = 404;

	private final ObjectStorage client;
	private final String namespace;
	private final String bucket;
	private final Duration linkTtl;

	@Override
	public boolean exists(String key) {
		try {
			client.headObject(HeadObjectRequest.builder()
				.namespaceName(namespace)
				.bucketName(bucket)
				.objectName(key)
				.build());
			return true;
		} catch (BmcException e) {
			if (e.getStatusCode() == NOT_FOUND) {
				return false;
			}
			throw failure("저장소 확인 실패", e);
		}
	}

	@Override
	public String signedUrl(String key, ObjectAccess access) {
		var details = CreatePreauthenticatedRequestDetails.builder()
			.name("ytcreator-" + UUID.randomUUID())
			.objectName(key)
			.accessType(parType(access))
			.timeExpires(Date.from(Instant.now().plus(linkTtl)))
			.build();
		try {
			var response = client.createPreauthenticatedRequest(CreatePreauthenticatedRequestRequest.builder()
				.namespaceName(namespace)
				.bucketName(bucket)
				.createPreauthenticatedRequestDetails(details)
				.build());
			return response.getPreauthenticatedRequest().getFullPath();
		} catch (BmcException e) {
			throw failure("링크 발급 실패", e);
		}
	}

	private static AccessType parType(ObjectAccess access) {
		return switch (access) {
			case READ -> AccessType.ObjectRead;
			case WRITE -> AccessType.ObjectWrite;
			case READ_WRITE -> AccessType.ObjectReadWrite;
		};
	}

	private static ObjectStoreException failure(String action, BmcException e) {
		return new ObjectStoreException(action + " — status=" + e.getStatusCode() + ", opcRequestId=" + e.getOpcRequestId());
	}
}
