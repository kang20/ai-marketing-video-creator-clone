package kang20.ytcreator.api.subtitle;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicLong;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.service.JwtSupport;
import kang20.ytcreator.domain.credit.service.CreditCountService;
import kang20.ytcreator.model.auth.UserRegistered;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@AutoConfigureMockMvc
class SubtitleWiringTest extends ContextTest {

	private static final AtomicLong USER_SEQ = new AtomicLong(909_090L);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtSupport jwtSupport;

	@Autowired
	private ApplicationEventPublisher eventPublisher;

	@Autowired
	private CreditCountService creditCountService;

	private Long userWithoutEntitlement;

	@BeforeEach
	void registerUser() {
		userWithoutEntitlement = USER_SEQ.incrementAndGet();
		eventPublisher.publishEvent(new UserRegistered(userWithoutEntitlement));
		long signupCredits = creditCountService.balance(userWithoutEntitlement);
		for (long spent = 0; spent < signupCredits; spent++) {
			creditCountService.decrement(userWithoutEntitlement);
		}
	}

	@Test
	@DisplayName("작업 열기는 실배선을 끝까지 타고 403 PAY_001 로 끝난다 — 이용권 게이트가 실제로 걸려 있다")
	void 열기는_실배선에서_이용권_게이트에_걸린다() throws Exception {
		ResultActions result = mockMvc.perform(post("/api/v1/jobs/subtitles").header(HttpHeaders.AUTHORIZATION, bearer()));

		result.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PAY_001"));
	}

	@Test
	@DisplayName("거부된 열기는 작업을 남기지 않는다 — 같은 트랜잭션이라 롤백된다")
	void 거부된_열기는_작업을_남기지_않는다() throws Exception {
		mockMvc.perform(post("/api/v1/jobs/subtitles").header(HttpHeaders.AUTHORIZATION, bearer()));

		ResultActions list = mockMvc.perform(get("/api/v1/jobs").header(HttpHeaders.AUTHORIZATION, bearer()));

		list.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.jobs").isEmpty());
	}

	private String bearer() {
		return "Bearer " + jwtSupport.issue(userWithoutEntitlement);
	}
}
