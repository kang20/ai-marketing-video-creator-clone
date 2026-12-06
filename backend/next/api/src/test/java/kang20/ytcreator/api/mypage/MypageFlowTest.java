package kang20.ytcreator.api.mypage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.model.AdminCreditGrant;
import kang20.ytcreator.domain.admin.model.AdminCreditStatus;
import kang20.ytcreator.domain.admin.service.AdminCreditService;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.domain.subtitle.service.SubtitleChain;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@AutoConfigureMockMvc
class MypageFlowTest extends ContextTest {

	private static final long SIGNUP_BALANCE = 3L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AuthService authService;

	@Autowired
	private JobService jobService;

	@Autowired
	private AdminCreditService adminCreditService;

	@Test
	@Verification({"credit-043", "mypage-001"})
	@DisplayName("새로 등록된 사용자의 마이페이지에는 잔고 3 과 작업 수 0 이 실린다")
	void 새로_등록된_사용자의_잔고는_3_이다() throws Exception {
		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("mypage-new"));

		ResultActions result = findMypage(login);

		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nickname").value(login.nickname()))
			.andExpect(jsonPath("$.data.credits").value(SIGNUP_BALANCE))
			.andExpect(jsonPath("$.data.jobCount").value(0))
			.andExpect(jsonPath("$.data.subscription.standing").value("NONE"));
	}

	@Test
	@Verification("credit-044")
	@DisplayName("같은 익명키로 다시 로그인해도 잔고가 더 오르지 않고 가입 지급 이력도 하나뿐이다")
	void 다시_로그인해도_잔고가_오르지_않는다() {
		String key = AnonymousKeyFixture.unique("mypage-relogin");
		LoginResult first = authService.loginByCode(key);

		authService.loginByCode(key);

		AdminCreditStatus status = adminCreditService.find(first.userId());
		assertThat(status.balance()).isEqualTo(SIGNUP_BALANCE);
		assertThat(status.grants()).extracting(AdminCreditGrant::type).containsExactly(CreditGrantType.SIGNUP);
	}

	@Test
	@Verification("mypage-006")
	@DisplayName("마이페이지 조회는 잔고 · 이용 기록 · 작업을 바꾸지 않는다")
	void 조회는_아무것도_바꾸지_않는다() throws Exception {
		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("mypage-readonly"));
		UserContext user = new UserContext(login.userId());
		jobService.open(user, SubtitleChain.PRODUCT);
		AdminCreditStatus before = adminCreditService.find(login.userId());
		List<Job> jobsBefore = jobService.list(user);

		findMypage(login).andExpect(status().isOk());
		findMypage(login).andExpect(status().isOk());

		AdminCreditStatus after = adminCreditService.find(login.userId());
		assertThat(after.balance()).isEqualTo(before.balance());
		assertThat(after.usages()).isEqualTo(before.usages());
		assertThat(jobService.list(user)).isEqualTo(jobsBefore);
	}

	private ResultActions findMypage(LoginResult login) throws Exception {
		return mockMvc.perform(get("/api/v1/mypage")
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + login.accessToken()));
	}
}
