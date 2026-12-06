package kang20.ytcreator.storage.object;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UnavailableObjectStoreTest {

	private static final String KEY = "jobs/1/source";

	private final UnavailableObjectStore store = new UnavailableObjectStore();

	@Test
	@Verification("job-102")
	@DisplayName("저장소 연동이 꺼져 있으면 저장소 확인은 가짜 결과 없이 실패한다")
	void 꺼져_있으면_확인은_실패한다() {
		assertThatThrownBy(() -> store.exists(KEY)).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	@Verification("job-102")
	@DisplayName("저장소 연동이 꺼져 있으면 링크 발급은 가짜 링크 없이 실패한다")
	void 꺼져_있으면_발급은_실패한다() {
		assertThatThrownBy(() -> store.signedUrl(KEY, ObjectAccess.WRITE)).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	@Verification("job-095")
	@DisplayName("저장소 연동 꺼짐 실패 메시지에 저장소 위치가 실리지 않는다")
	void 꺼짐_실패에_위치가_실리지_않는다() {
		assertThatThrownBy(() -> store.exists(KEY)).hasMessageNotContaining(KEY);
		assertThatThrownBy(() -> store.signedUrl(KEY, ObjectAccess.READ)).hasMessageNotContaining(KEY);
	}
}
