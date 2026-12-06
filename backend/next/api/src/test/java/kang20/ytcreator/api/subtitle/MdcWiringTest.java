package kang20.ytcreator.api.subtitle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.api.support.error.ApiControllerAdvice;
import kang20.ytcreator.domain.auth.service.JwtSupport;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.support.logging.RequestId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class MdcWiringTest extends ContextTest {

	private static final Long USER = 808_080L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtSupport jwtSupport;

	@MockitoBean
	private JobService jobService;

	private final ListAppender<ILoggingEvent> captured = new ListAppender<>();

	private Logger adviceLogger;

	@BeforeEach
	void capture() {
		adviceLogger = (Logger) LoggerFactory.getLogger(ApiControllerAdvice.class);
		captured.start();
		adviceLogger.addAppender(captured);
	}

	@AfterEach
	void release() {
		adviceLogger.detachAppender(captured);
		captured.stop();
	}

	@Test
	@DisplayName("서버 오류 로그는 requestId 를 달고 나간다 — MDC 필터가 실제 체인에 걸려 있다")
	void 서버_오류_로그에_requestId_가_실린다() throws Exception {
		when(jobService.list(any())).thenThrow(new IllegalStateException("db unavailable"));

		mockMvc.perform(get("/api/v1/jobs").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtSupport.issue(USER)))
			.andExpect(status().isInternalServerError());

		assertThat(captured.list).isNotEmpty().allSatisfy(event ->
			assertThat(event.getMDCPropertyMap()).containsKey(RequestId.MDC_KEY));
	}
}
