package kang20.ytcreator.domain.job.service.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.storage.object.ObjectAccess;
import kang20.ytcreator.storage.object.ObjectStore;
import kang20.ytcreator.storage.object.UnavailableObjectStore;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ArtifactStorageTest {

	private final ArtifactStorage unavailable = new ArtifactStorage(new UnavailableObjectStore());

	@Test
	@Verification("job-086")
	@DisplayName("산출물의 저장소 위치는 서버가 작업 번호로 정한다 — jobs/{작업 번호}/{산출물 이름}")
	void 산출물_위치는_작업_번호_아래다() {
		String location = unavailable.locationOf(17L, "draft");

		assertThat(location).isEqualTo("jobs/17/draft");
	}

	@Test
	@Verification("job-086")
	@DisplayName("링크는 산출물 위치 그대로 저장소에 발급받는다")
	void 링크는_위치로_발급받는다() {
		ObjectStore objectStore = mock();
		when(objectStore.signedUrl("jobs/17/draft", ObjectAccess.WRITE)).thenReturn("https://storage.example.com/p/token/o/jobs/17/draft");

		String url = new ArtifactStorage(objectStore).signedUrl("jobs/17/draft", ArtifactAccess.WRITE);

		assertThat(url).isEqualTo("https://storage.example.com/p/token/o/jobs/17/draft");
	}

	@Test
	@Verification("job-105")
	@DisplayName("편집 링크는 저장소에 읽기·쓰기 링크로 발급받는다")
	void 편집_링크는_읽기_쓰기로_발급받는다() {
		ObjectStore objectStore = mock();
		when(objectStore.signedUrl("jobs/17/script", ObjectAccess.READ_WRITE)).thenReturn("https://storage.example.com/p/token/o/jobs/17/script");

		String url = new ArtifactStorage(objectStore).signedUrl("jobs/17/script", ArtifactAccess.READ_WRITE);

		assertThat(url).isEqualTo("https://storage.example.com/p/token/o/jobs/17/script");
	}

	@Test
	@Verification("job-100")
	@DisplayName("저장소 확인은 산출물 위치 그대로 저장소에 묻는다")
	void 확인은_위치로_묻는다() {
		ObjectStore objectStore = mock();
		when(objectStore.exists("jobs/17/draft")).thenReturn(true);

		boolean exists = new ArtifactStorage(objectStore).exists("jobs/17/draft");

		assertThat(exists).isTrue();
	}

	@Test
	@Verification("job-102")
	@DisplayName("단명 링크 발급은 아직 구현이 없어 부르면 실패한다")
	void 링크_발급은_아직_실패한다() {
		ThrowingCallable issue = () -> unavailable.signedUrl("jobs/17/draft", ArtifactAccess.READ);

		assertThatThrownBy(issue).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	@Verification("job-095")
	@DisplayName("링크 발급 실패에 저장소 위치가 실리지 않는다")
	void 링크_발급_실패에_위치가_실리지_않는다() {
		ThrowingCallable issue = () -> unavailable.signedUrl("jobs/17/draft", ArtifactAccess.WRITE);

		assertThatThrownBy(issue).hasMessageNotContaining("jobs/17");
	}

	@Test
	@Verification("job-102")
	@DisplayName("임시 저장소 조회는 조용히 성공하지 않는다")
	void 저장소_확인은_아직_실패한다() {
		ThrowingCallable exists = () -> unavailable.exists("jobs/17/draft");

		assertThatThrownBy(exists).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	@Verification("job-102")
	@DisplayName("임시 링크 발급은 가짜 링크를 만들지 않는다")
	void 링크_발급은_가짜_링크를_만들지_않는다() {
		ThrowingCallable issue = () -> unavailable.signedUrl("jobs/17/draft", ArtifactAccess.WRITE);

		assertThatThrownBy(issue).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	@Verification("job-095")
	@DisplayName("저장소 확인 실패에 저장소 위치가 실리지 않는다")
	void 저장소_확인_실패에_위치가_실리지_않는다() {
		ThrowingCallable exists = () -> unavailable.exists("jobs/17/draft");

		assertThatThrownBy(exists).hasMessageNotContaining("jobs/17");
	}
}
