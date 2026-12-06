package kang20.ytcreator.domain.subtitle.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WorkOrderTest {

	@Test
	@Verification("job-078")
	@DisplayName("작업 큐 메시지에는 작업 번호 · 워커 단계 · 입력 위치 · 산출물 위치를 싣는다")
	void 의뢰에는_네_값이_실린다() {
		WorkOrder order = new WorkOrder(7L, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"), null);

		assertThat(order).extracting(WorkOrder::jobId, WorkOrder::stage, WorkOrder::inputs, WorkOrder::outputs)
			.containsExactly(7L, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"));
	}

	@Test
	@DisplayName("의뢰의 위치 목록은 만든 뒤 바뀌지 않는다")
	void 위치_목록은_불변이다() {
		List<String> inputs = new ArrayList<>(List.of("jobs/7/source"));
		WorkOrder order = new WorkOrder(7L, SubtitleWorkerStage.SCRIPT, inputs, List.of("jobs/7/script"), null);

		inputs.add("jobs/7/extra");

		assertThat(order.inputs()).containsExactly("jobs/7/source");
	}

	@Test
	@DisplayName("작업 번호 없는 의뢰는 만들 수 없다")
	void 작업_번호_없이는_만들_수_없다() {
		assertThatThrownBy(() -> new WorkOrder(null, SubtitleWorkerStage.SCRIPT, List.of(), List.of(), null))
			.isInstanceOf(NullPointerException.class);
	}

	@Test
	@DisplayName("워커 단계 없는 의뢰는 만들 수 없다")
	void 단계_없이는_만들_수_없다() {
		assertThatThrownBy(() -> new WorkOrder(7L, null, List.of(), List.of(), null))
			.isInstanceOf(NullPointerException.class);
	}
}
