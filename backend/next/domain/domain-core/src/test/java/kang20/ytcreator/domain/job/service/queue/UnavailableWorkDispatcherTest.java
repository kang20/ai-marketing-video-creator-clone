package kang20.ytcreator.domain.job.service.queue;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UnavailableWorkDispatcherTest {

	@Test
	@Verification("job-081")
	@DisplayName("큐가 꺼진 처리 의뢰는 조용히 삼키지 않는다 — 삼키면 아웃박스가 완료로 표시된다")
	void 큐가_꺼진_의뢰는_실패한다() {
		ThrowingCallable dispatch = () -> new UnavailableWorkDispatcher().dispatch(SubtitleChain.PRODUCT,
			new WorkOrder(1L, SubtitleWorkerStage.SCRIPT, List.of("jobs/1/source"), List.of("jobs/1/script"), null));

		assertThatThrownBy(dispatch).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	@Verification("job-095")
	@DisplayName("큐가 꺼진 처리 의뢰의 실패 메시지에 저장소 위치가 실리지 않는다")
	void 실패_메시지에_위치가_실리지_않는다() {
		ThrowingCallable dispatch = () -> new UnavailableWorkDispatcher().dispatch(SubtitleChain.PRODUCT,
			new WorkOrder(1L, SubtitleWorkerStage.SCRIPT, List.of("jobs/1/source"), List.of("jobs/1/script"), null));

		assertThatThrownBy(dispatch).hasMessageNotContaining("jobs/1");
	}
}
