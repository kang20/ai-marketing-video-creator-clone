package kang20.ytcreator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.Duration;
import kang20.ytcreator.domain.job.model.DispatchKind;
import kang20.ytcreator.support.monitoring.job.JobMetricRecorder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class MetricsExportTest extends ContextTest {

	private static final String PROMETHEUS = "/actuator/prometheus";

	private static final String HEALTH = "/actuator/health";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JobMetricRecorder jobMetricRecorder;

	@Test
	@DisplayName("HTTP 요청 시간은 분위수를 계산할 수 있게 히스토그램 버킷으로 나간다")
	void HTTP_요청_시간은_히스토그램_버킷으로_나간다() throws Exception {
		mockMvc.perform(get(HEALTH));

		String scraped = scrape();

		assertThat(scraped).contains("http_server_requests_seconds_bucket{");
	}

	@Test
	@DisplayName("업무 지표는 ytcreator_ 접두의 이름으로 운영 엔드포인트에 나간다")
	void 업무_지표는_접두를_붙여_내보낸다() throws Exception {
		jobMetricRecorder.dispatched("SAMPLE", "WORK", DispatchKind.FIRST);

		String scraped = scrape();

		assertThat(scraped).contains("ytcreator_worker_dispatch_total{")
			.contains("kind=\"first\"");
	}

	@Test
	@DisplayName("단계 처리 시간은 초 단위 히스토그램 버킷으로 나간다")
	void 단계_처리_시간은_초_단위_버킷으로_나간다() throws Exception {
		jobMetricRecorder.stageTook("SAMPLE", "WORK", Duration.ofMinutes(3));

		String scraped = scrape();

		assertThat(scraped).contains("ytcreator_worker_stage_seconds_bucket{");
	}

	private String scrape() throws Exception {
		return mockMvc.perform(get(PROMETHEUS)).andReturn().getResponse().getContentAsString();
	}
}
