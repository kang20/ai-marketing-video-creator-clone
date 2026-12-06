package kang20.ytcreator.storage.object;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.oracle.bmc.model.BmcException;
import com.oracle.bmc.objectstorage.ObjectStorage;
import com.oracle.bmc.objectstorage.model.CreatePreauthenticatedRequestDetails;
import com.oracle.bmc.objectstorage.model.CreatePreauthenticatedRequestDetails.AccessType;
import com.oracle.bmc.objectstorage.model.PreauthenticatedRequest;
import com.oracle.bmc.objectstorage.requests.CreatePreauthenticatedRequestRequest;
import com.oracle.bmc.objectstorage.requests.HeadObjectRequest;
import com.oracle.bmc.objectstorage.responses.CreatePreauthenticatedRequestResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OciObjectStoreTest {

	private static final String KEY = "jobs/7/source";

	private static final String FULL_PATH =
		"https://test-ns.objectstorage.ap-osaka-1.oci.customer-oci.com/p/secret-token/n/test-ns/b/test-bucket/o/jobs/7/source";

	private final ObjectStorage client = mock();

	private final OciObjectStore store = new OciObjectStore(client, "test-ns", "test-bucket", Duration.ofMinutes(15));

	@Test
	@Verification({"job-100", "subtitle-059"})
	@DisplayName("HeadObject 가 답하면 산출물이 있다")
	void HeadObject_가_답하면_있다() {
		boolean exists = store.exists(KEY);

		assertThat(exists).isTrue();
	}

	@Test
	@Verification({"job-100", "subtitle-059"})
	@DisplayName("존재 확인은 그 버킷의 그 위치에 HeadObject 를 보낸다")
	void 존재_확인은_HeadObject_를_보낸다() {
		store.exists(KEY);

		ArgumentCaptor<HeadObjectRequest> request = ArgumentCaptor.forClass(HeadObjectRequest.class);
		verify(client).headObject(request.capture());
		assertThat(request.getValue().getNamespaceName()).isEqualTo("test-ns");
		assertThat(request.getValue().getBucketName()).isEqualTo("test-bucket");
		assertThat(request.getValue().getObjectName()).isEqualTo(KEY);
	}

	@Test
	@Verification({"job-100", "subtitle-059"})
	@DisplayName("HeadObject 가 없음(404)을 답하면 산출물이 없다")
	void 없음_404_면_없다() {
		when(client.headObject(any())).thenThrow(new BmcException(404, "ObjectNotFound", "not found", "req-1"));

		boolean exists = store.exists(KEY);

		assertThat(exists).isFalse();
	}

	@Test
	@Verification("job-101")
	@DisplayName("없음(404)이 아닌 저장소 오류는 없음으로 보지 않고 저장소 확인 실패로 올린다")
	void 그_밖의_오류는_확인_실패다() {
		when(client.headObject(any())).thenThrow(new BmcException(500, "InternalServerError", "boom", "req-1"));

		assertThatThrownBy(() -> store.exists(KEY)).isInstanceOf(ObjectStoreException.class);
	}

	@Test
	@Verification("job-095")
	@DisplayName("저장소 확인 실패 메시지에 저장소 위치가 실리지 않는다")
	void 확인_실패에_위치가_실리지_않는다() {
		when(client.headObject(any())).thenThrow(new BmcException(403, "NotAuthorized", "denied " + KEY, "req-1"));

		assertThatThrownBy(() -> store.exists(KEY)).hasMessageNotContaining(KEY).hasNoCause();
	}

	@Test
	@Verification("job-098")
	@DisplayName("읽기 링크는 그 산출물 하나에 거는 읽기 전용 사전 인증 요청이다")
	void 읽기_링크는_읽기_전용_PAR_다() {
		parReturns();

		store.signedUrl(KEY, ObjectAccess.READ);

		CreatePreauthenticatedRequestDetails details = requested();
		assertThat(details.getObjectName()).isEqualTo(KEY);
		assertThat(details.getAccessType()).isEqualTo(AccessType.ObjectRead);
	}

	@Test
	@Verification("job-098")
	@DisplayName("쓰기 링크는 그 산출물 하나에 거는 쓰기 전용 사전 인증 요청이다")
	void 쓰기_링크는_쓰기_전용_PAR_다() {
		parReturns();

		store.signedUrl(KEY, ObjectAccess.WRITE);

		CreatePreauthenticatedRequestDetails details = requested();
		assertThat(details.getObjectName()).isEqualTo(KEY);
		assertThat(details.getAccessType()).isEqualTo(AccessType.ObjectWrite);
	}

	@Test
	@Verification("job-105")
	@DisplayName("편집 링크는 그 산출물 하나에 거는 읽기·쓰기 사전 인증 요청이다")
	void 편집_링크는_읽기_쓰기_PAR_다() {
		parReturns();

		store.signedUrl(KEY, ObjectAccess.READ_WRITE);

		CreatePreauthenticatedRequestDetails details = requested();
		assertThat(details.getObjectName()).isEqualTo(KEY);
		assertThat(details.getAccessType()).isEqualTo(AccessType.ObjectReadWrite);
	}

	@Test
	@Verification("job-098")
	@DisplayName("링크는 사전 인증 요청이 돌려준 전체 주소 그대로다")
	void 링크는_사전_인증_요청의_전체_주소다() {
		parReturns();

		String url = store.signedUrl(KEY, ObjectAccess.READ);

		assertThat(url).isEqualTo(FULL_PATH);
	}

	@Test
	@Verification("job-098")
	@DisplayName("링크는 클라이언트의 엔드포인트로 조립하지 않는다 — 엔드포인트는 치환 전 템플릿일 수 있다")
	void 링크는_엔드포인트로_조립하지_않는다() {
		parReturns();

		store.signedUrl(KEY, ObjectAccess.READ);

		verify(client, never()).getEndpoint();
	}

	@Test
	@Verification("job-099")
	@DisplayName("링크는 발급하고 15분 뒤에 만료된다")
	void 링크는_15분_뒤_만료된다() {
		parReturns();

		store.signedUrl(KEY, ObjectAccess.READ);

		Instant expires = requested().getTimeExpires().toInstant();
		assertThat(expires).isCloseTo(Instant.now().plus(Duration.ofMinutes(15)), within(5, ChronoUnit.SECONDS));
	}

	@Test
	@Verification("job-095")
	@DisplayName("링크 발급 실패 메시지에 저장소 위치가 실리지 않는다")
	void 발급_실패에_위치가_실리지_않는다() {
		when(client.createPreauthenticatedRequest(any()))
			.thenThrow(new BmcException(500, "InternalServerError", "boom " + KEY, "req-1"));

		assertThatThrownBy(() -> store.signedUrl(KEY, ObjectAccess.READ))
			.isInstanceOf(ObjectStoreException.class)
			.hasMessageNotContaining(KEY)
			.hasNoCause();
	}

	private void parReturns() {
		when(client.createPreauthenticatedRequest(any())).thenReturn(CreatePreauthenticatedRequestResponse.builder()
			.preauthenticatedRequest(PreauthenticatedRequest.builder().fullPath(FULL_PATH).build())
			.build());
	}

	private CreatePreauthenticatedRequestDetails requested() {
		ArgumentCaptor<CreatePreauthenticatedRequestRequest> request =
			ArgumentCaptor.forClass(CreatePreauthenticatedRequestRequest.class);
		verify(client).createPreauthenticatedRequest(request.capture());
		assertThat(request.getValue().getNamespaceName()).isEqualTo("test-ns");
		assertThat(request.getValue().getBucketName()).isEqualTo("test-bucket");
		return request.getValue().getCreatePreauthenticatedRequestDetails();
	}
}
