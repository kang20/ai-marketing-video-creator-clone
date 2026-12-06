package kang20.ytcreator.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.api.support.admin.AdminReasonedRequest;
import kang20.ytcreator.domain.admin.model.AdminAccountCreation;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.domain.admin.model.OperatorFeature;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.domain.auth.service.JwtSupport;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.domain.admin.service.AdminAccountService;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@AutoConfigureMockMvc
@Import(AdminGateTest.ProbeController.class)
@ExtendWith(OutputCaptureExtension.class)
class AdminGateTest extends ContextTest {

	private static final int SIGNUP_BALANCE = 3;

	private static final String ADMIN_KEY = "X-Admin-Key";

	private static final String MEMBER_VIEW = "test.member-view";

	private static final String OTHER = "test.other";

	private static final String MEMBER_NOTE = "test.member-note";

	private static final String MEMBERS_PATH = "/api/v1/admin/test-probe/members";

	private static final String OTHER_PATH = "/api/v1/admin/test-probe/other";

	private static final String NOTE_PATH = "/api/v1/admin/test-probe/members/{memberId}/note";

	private static final String UNMARKED_PATH = "/api/v1/admin/test-probe/unmarked";

	private static final String USER_PATH = "/api/v1/users/me";

	private static final String FORCE_RELOGIN_PATH = "/api/v1/admin/users/{userId}/force-relogin";

	private static final String CREDIT_PATH = "/api/v1/admin/users/{userId}/credits";

	private static final String REASON_BODY = "{\"reason\":\"운영 확인\"}";

	private static final AtomicInteger IP_SEQ = new AtomicInteger();

	private static final AtomicInteger NOTES = new AtomicInteger();

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AdminAccountService accountService;

	@Autowired
	private JwtSupport jwtSupport;

	@Autowired
	private AuthService authService;

	@Autowired
	private DataSource dataSource;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping handlerMapping;

	private AdminKeyIssueResult master;

	@RestController
	static class ProbeController {

		@AdminFeature(MEMBER_VIEW)
		@GetMapping(MEMBERS_PATH)
		public String members() {
			return "members";
		}

		@AdminFeature(OTHER)
		@GetMapping(OTHER_PATH)
		public String other() {
			return "other";
		}

		@AdminFeature(MEMBER_NOTE)
		@PostMapping(NOTE_PATH)
		@ResponseStatus(HttpStatus.NO_CONTENT)
		public void note(@PathVariable Long memberId, @RequestBody NoteRequest request) {
			NOTES.incrementAndGet();
		}

		@GetMapping(UNMARKED_PATH)
		public String unmarked() {
			return "unmarked";
		}
	}

	public record NoteRequest(String reason) implements AdminReasonedRequest {
	}

	@BeforeEach
	void setUp() throws SQLException {
		execute("delete from admin_audits");
		execute("delete from admin_permissions");
		execute("delete from admin_accounts");
		NOTES.set(0);
		master = accountService.create(new AdminAccountCreation("master", AdminGrade.MASTER));
	}

	@Test
	@Verification("admin-010")
	@DisplayName("유효한 운영자 키를 낸 요청은 운영자 경로를 통과하고 그 운영자로 감사 기록에 남는다")
	void 유효한_키는_통과하고_그_운영자로_식별된다() throws Exception {
		ResultActions result = admin(get(MEMBERS_PATH), master.key());

		result.andExpect(status().isOk()).andExpect(content().string("members"));
		assertThat(audits()).singleElement().extracting(row -> row.get("account_id"))
			.isEqualTo(master.accountId());
	}

	@Test
	@Verification("admin-011")
	@DisplayName("키 없음 · 틀린 키 · 폐기된 계정의 키는 같은 401 응답이다")
	void 인증_실패는_모두_같은_응답이다() throws Exception {
		AdminKeyIssueResult revoked = createOperator();
		accountService.revoke(revoked.accountId());

		String missing = bodyOf(mockMvc.perform(get(MEMBERS_PATH).with(fromNewIp())), 401);
		String wrong = bodyOf(admin(get(MEMBERS_PATH), "ytca_wrong0000000000000000000000000000000000"), 401);
		String revokedKey = bodyOf(admin(get(MEMBERS_PATH), revoked.key()), 401);

		assertThat(List.of(wrong, revokedKey)).containsOnly(missing);
		assertThat(missing).contains(ErrorType.UNAUTHORIZED.getCode());
	}

	@Test
	@Verification("admin-012")
	@DisplayName("유효한 사용자 토큰만 낸 요청은 운영자 경로를 통과하지 않는다")
	void 사용자_토큰으로는_운영자_경로를_못_쓴다() throws Exception {
		ResultActions result = mockMvc.perform(get(MEMBERS_PATH)
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtSupport.issue(1L))
			.with(fromNewIp()));

		assertRejected(result, ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("admin-013")
	@DisplayName("운영자 키만 낸 요청은 사용자 경로를 통과하지 않는다")
	void 운영자_키로는_사용자_경로를_못_쓴다() throws Exception {
		ResultActions result = admin(get(USER_PATH), master.key());

		assertRejected(result, ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("admin-014")
	@DisplayName("기능 권한이 없는 운영자는 401 이 아니라 403 AUTH_003 으로 거부된다")
	void 기능_권한이_없으면_403_이다() throws Exception {
		AdminKeyIssueResult operator = createOperator();

		ResultActions result = admin(get(MEMBERS_PATH), operator.key());

		assertRejected(result, ErrorType.FORBIDDEN);
	}

	@Test
	@DisplayName("기능 키가 붙지 않은 운영자 경로는 MASTER 라도 403 이다")
	void 기능_키가_없는_경로는_거부된다() throws Exception {
		ResultActions result = admin(get(UNMARKED_PATH), master.key());

		assertRejected(result, ErrorType.FORBIDDEN);
	}

	@Test
	@Verification("admin-015")
	@DisplayName("같은 IP 에서 키 인증이 1분에 10회를 넘게 실패하면 맞는 키도 429 AUTH_006 이다")
	void 실패가_많은_IP_는_맞는_키도_429_다() throws Exception {
		String ip = newIp();
		for (int i = 0; i < 11; i++) {
			mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, "ytca_wrong").with(fromIp(ip)));
		}

		ResultActions result = mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, master.key()).with(fromIp(ip)));

		assertRejected(result, ErrorType.TOO_MANY_AUTH_FAILURES);
	}

	@Test
	@Verification("admin-015")
	@DisplayName("한 IP 가 막혀도 다른 IP 의 맞는 키는 통과한다")
	void 다른_IP_는_막히지_않는다() throws Exception {
		String ip = newIp();
		for (int i = 0; i < 11; i++) {
			mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, "ytca_wrong").with(fromIp(ip)));
		}

		ResultActions result = admin(get(MEMBERS_PATH), master.key());

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("admin-016")
	@DisplayName("MASTER 는 MASTER 전용 기능과 다른 운영자 기능을 모두 쓴다")
	void MASTER_는_모든_기능을_쓴다() throws Exception {
		admin(get(MEMBERS_PATH), master.key()).andExpect(status().isOk());
		admin(get(OTHER_PATH), master.key()).andExpect(status().isOk());

		ResultActions created = admin(post("/api/v1/admin/accounts").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"partner\",\"grade\":\"OPERATOR\",\"reason\":\"동료 합류\"}"), master.key());

		created.andExpect(status().isOk());
	}

	@Test
	@Verification("admin-002")
	@DisplayName("OPERATOR 는 운영자 계정을 만들거나 폐기하거나 등급을 바꿀 수 없다")
	void OPERATOR_는_계정을_관리하지_못한다() throws Exception {
		AdminKeyIssueResult operator = createOperator();

		assertRejected(admin(post("/api/v1/admin/accounts").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"x\",\"grade\":\"MASTER\",\"reason\":\"r\"}"), operator.key()), ErrorType.FORBIDDEN);
		assertRejected(admin(post("/api/v1/admin/accounts/{id}/revoke", master.accountId())
			.contentType(MediaType.APPLICATION_JSON).content(REASON_BODY), operator.key()), ErrorType.FORBIDDEN);
		assertRejected(admin(put("/api/v1/admin/accounts/{id}/grade", operator.accountId())
			.contentType(MediaType.APPLICATION_JSON).content("{\"grade\":\"MASTER\",\"reason\":\"r\"}"),
			operator.key()), ErrorType.FORBIDDEN);
		admin(get(MEMBERS_PATH), master.key()).andExpect(status().isOk());
	}

	@Test
	@Verification("admin-001")
	@DisplayName("MASTER 가 만든 MASTER 계정의 키는 바로 MASTER 로 통과한다")
	void 만든_MASTER_계정은_MASTER_로_판정된다() throws Exception {
		String key = createViaApi("MASTER");

		ResultActions result = admin(get(MEMBERS_PATH), key);

		result.andExpect(status().isOk());
	}

	@Test
	@Verification("admin-001")
	@DisplayName("MASTER 가 만든 OPERATOR 계정의 키는 인증되지만 OPERATOR 로 판정된다")
	void 만든_OPERATOR_계정은_OPERATOR_로_판정된다() throws Exception {
		String key = createViaApi("OPERATOR");

		ResultActions result = admin(get(MEMBERS_PATH), key);

		assertRejected(result, ErrorType.FORBIDDEN);
	}

	@Test
	@Verification({"admin-005", "admin-006"})
	@DisplayName("발급 응답의 키는 ytca_ 로 시작하고 원문은 운영자 계정 · 감사 기록 저장소에 없다")
	void 발급한_키_원문은_응답에만_있다() throws Exception {
		String key = createViaApi("OPERATOR");

		assertThat(key).startsWith("ytca_");
		assertThat(rows("admin_accounts")).isNotEmpty().allSatisfy(row -> assertNoKey(row, key));
		assertThat(audits()).isNotEmpty().allSatisfy(row -> assertNoKey(row, key));
	}

	@Test
	@Verification("admin-003")
	@DisplayName("MASTER 가 OPERATOR 를 MASTER 로 바꾸면 그 운영자의 다음 요청부터 MASTER 로 판정한다")
	void 등급을_바꾸면_다음_요청부터_반영된다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		admin(get(MEMBERS_PATH), operator.key()).andExpect(status().isForbidden());

		admin(put("/api/v1/admin/accounts/{id}/grade", operator.accountId()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"grade\":\"MASTER\",\"reason\":\"승격\"}"), master.key()).andExpect(status().isNoContent());

		admin(get(MEMBERS_PATH), operator.key()).andExpect(status().isOk());
	}

	@Test
	@Verification("admin-004")
	@DisplayName("MASTER 가 폐기한 운영자 계정의 키는 바로 401 이다")
	void 폐기한_계정의_키는_401_이다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		enable(operator, MEMBER_VIEW);

		admin(post("/api/v1/admin/accounts/{id}/revoke", operator.accountId()).contentType(MediaType.APPLICATION_JSON)
			.content(REASON_BODY), master.key()).andExpect(status().isNoContent());

		assertRejected(admin(get(MEMBERS_PATH), operator.key()), ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("admin-007")
	@DisplayName("키를 다시 발급하면 이전 키는 401 이고 새 키는 통과한다")
	void 재발급하면_이전_키는_401_이다() throws Exception {
		MvcResult reissued = admin(post("/api/v1/admin/accounts/{id}/key", master.accountId())
			.contentType(MediaType.APPLICATION_JSON).content(REASON_BODY), master.key())
			.andExpect(status().isOk()).andReturn();
		String newKey = JsonPath.read(reissued.getResponse().getContentAsString(), "$.data.key");

		assertRejected(admin(get(MEMBERS_PATH), master.key()), ErrorType.UNAUTHORIZED);
		admin(get(MEMBERS_PATH), newKey).andExpect(status().isOk());
	}

	@Test
	@Verification("admin-030")
	@DisplayName("마지막 남은 MASTER 를 폐기하면 409 ADMIN_001 이고 그 키는 계속 쓴다")
	void 마지막_MASTER_는_폐기되지_않는다() throws Exception {
		ResultActions result = admin(post("/api/v1/admin/accounts/{id}/revoke", master.accountId())
			.contentType(MediaType.APPLICATION_JSON).content(REASON_BODY), master.key());

		assertRejected(result, ErrorType.ADMIN_LAST_MASTER);
		admin(get(MEMBERS_PATH), master.key()).andExpect(status().isOk());
	}

	@Test
	@Verification({"admin-017", "admin-031"})
	@DisplayName("새 OPERATOR 는 기능을 못 쓰다가 MASTER 가 켜 주면 다음 요청부터 쓴다")
	void 켜_준_기능은_다음_요청부터_쓴다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		admin(get(MEMBERS_PATH), operator.key()).andExpect(status().isForbidden());

		enable(operator, MEMBER_VIEW);

		admin(get(MEMBERS_PATH), operator.key()).andExpect(status().isOk());
		admin(get(OTHER_PATH), operator.key()).andExpect(status().isForbidden());
	}

	@Test
	@Verification("admin-018")
	@DisplayName("MASTER 가 끈 기능은 OPERATOR 가 쓸 수 없다")
	void 끈_기능은_쓸_수_없다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		enable(operator, MEMBER_VIEW);

		changePermission(operator, MEMBER_VIEW, false).andExpect(status().isNoContent());

		assertRejected(admin(get(MEMBERS_PATH), operator.key()), ErrorType.FORBIDDEN);
	}

	@Test
	@Verification("admin-019")
	@DisplayName("MASTER 전용 기능을 OPERATOR 에게 켜려 하면 400 이고 그 OPERATOR 는 여전히 못 쓴다")
	void MASTER_전용_기능은_켤_수_없다() throws Exception {
		AdminKeyIssueResult operator = createOperator();

		ResultActions result = changePermission(operator, "account.create", true);

		assertRejected(result, ErrorType.INVALID_REQUEST);
		assertRejected(admin(post("/api/v1/admin/accounts").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"x\",\"grade\":\"MASTER\",\"reason\":\"r\"}"), operator.key()), ErrorType.FORBIDDEN);
	}

	@Test
	@Verification("admin-019")
	@DisplayName("OPERATOR 가 강제 재로그인하면 403 AUTH_003 이다")
	void OPERATOR_는_강제_재로그인을_못_쓴다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		Long userId = authService.loginByCode(AnonymousKeyFixture.unique("gate-force-relogin")).userId();

		ResultActions result = admin(post(FORCE_RELOGIN_PATH, userId)
			.contentType(MediaType.APPLICATION_JSON).content(REASON_BODY), operator.key());

		assertRejected(result, ErrorType.FORBIDDEN);
	}

	@Test
	@Verification("admin-019")
	@DisplayName("강제 재로그인 기능을 OPERATOR 에게 켜려 하면 400 이고 그 OPERATOR 는 여전히 못 쓴다")
	void 강제_재로그인은_OPERATOR_에게_켤_수_없다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		Long userId = authService.loginByCode(AnonymousKeyFixture.unique("gate-force-relogin-grant")).userId();

		ResultActions result = changePermission(operator, MasterFeature.USER_FORCE_RELOGIN, true);

		assertRejected(result, ErrorType.INVALID_REQUEST);
		assertRejected(admin(post(FORCE_RELOGIN_PATH, userId)
			.contentType(MediaType.APPLICATION_JSON).content(REASON_BODY), operator.key()), ErrorType.FORBIDDEN);
	}

	@Test
	@Verification("admin-017")
	@DisplayName("MASTER 가 OPERATOR 에게 횟수권 수동 지급을 켜 주면 다음 요청부터 실제 경로로 지급한다")
	void 켜_준_수동_지급은_실제_경로로_쓴다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		Long userId = authService.loginByCode(AnonymousKeyFixture.unique("gate-credit-grant")).userId();
		String body = "{\"count\":2,\"reason\":\"장애 보상\"}";
		assertRejected(admin(post(CREDIT_PATH, userId).contentType(MediaType.APPLICATION_JSON).content(body),
			operator.key()), ErrorType.FORBIDDEN);

		enable(operator, OperatorFeature.CREDIT_GRANT);

		admin(post(CREDIT_PATH, userId).contentType(MediaType.APPLICATION_JSON).content(body), operator.key())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.balance").value(SIGNUP_BALANCE + 2));
	}

	@Test
	@Verification("admin-020")
	@DisplayName("한 OPERATOR 에게 켠 기능은 다른 OPERATOR 에게 적용되지 않는다")
	void 기능_권한은_OPERATOR_마다_따로다() throws Exception {
		AdminKeyIssueResult granted = createOperator();
		AdminKeyIssueResult other = createOperator();

		enable(granted, MEMBER_VIEW);

		admin(get(MEMBERS_PATH), granted.key()).andExpect(status().isOk());
		assertRejected(admin(get(MEMBERS_PATH), other.key()), ErrorType.FORBIDDEN);
	}

	@Test
	@Verification("admin-021")
	@DisplayName("운영자 요청이 끝나면 운영자 · 시각 · 기능 · 대상 · 결과 · 사유가 감사 기록에 남는다")
	void 운영자_요청은_감사_기록에_남는다() throws Exception {
		admin(post(NOTE_PATH, 42).contentType(MediaType.APPLICATION_JSON).content(REASON_BODY), master.key())
			.andExpect(status().isNoContent());

		assertThat(audits()).singleElement().satisfies(row -> {
			assertThat(row).containsEntry("account_id", master.accountId())
				.containsEntry("feature", MEMBER_NOTE)
				.containsEntry("target", "memberId=42")
				.containsEntry("result", "SUCCESS")
				.containsEntry("http_status", 204)
				.containsEntry("reason", "운영 확인")
				.containsEntry("request_path", "/api/v1/admin/test-probe/members/42/note");
			assertThat(row.get("requested_at")).isNotNull();
		});
	}

	@Test
	@Verification("admin-021")
	@DisplayName("처리 중 거부된 운영자 기능도 실패 결과로 감사 기록에 남는다")
	void 처리_실패도_감사_기록에_남는다() throws Exception {
		admin(post("/api/v1/admin/accounts/{id}/revoke", master.accountId()).contentType(MediaType.APPLICATION_JSON)
			.content(REASON_BODY), master.key());

		assertThat(audits()).singleElement().satisfies(row -> assertThat(row)
			.containsEntry("feature", "account.revoke")
			.containsEntry("target", "accountId=" + master.accountId())
			.containsEntry("result", "FAILED")
			.containsEntry("http_status", 409));
	}

	@Test
	@Verification("admin-034")
	@DisplayName("틀린 키로 거부된 요청은 감사 기록에 남지 않는다")
	void 인증_실패는_감사_기록에_남지_않는다() throws Exception {
		admin(get(MEMBERS_PATH), "ytca_wrong");

		assertThat(audits()).isEmpty();
	}

	@Test
	@Verification("admin-034")
	@DisplayName("실패 제한으로 거부된 요청은 감사 기록에 남지 않는다")
	void 실패_제한은_감사_기록에_남지_않는다() throws Exception {
		String ip = newIp();
		for (int i = 0; i < 11; i++) {
			mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, "ytca_wrong").with(fromIp(ip)));
		}

		mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, master.key()).with(fromIp(ip)));

		assertThat(audits()).isEmpty();
	}

	@Test
	@Verification("admin-034")
	@DisplayName("틀린 메서드로 낸 키 없는 요청은 감사 기록에 남지 않는다")
	void 틀린_메서드의_인증_실패는_감사_기록에_남지_않는다() throws Exception {
		mockMvc.perform(delete("/api/v1/admin/accounts").with(fromNewIp()));

		assertThat(audits()).isEmpty();
	}

	@Test
	@Verification("admin-035")
	@DisplayName("키 인증 실패는 요청 IP 와 함께 로그에 남는다")
	void 인증_실패는_IP_와_함께_로그에_남는다(CapturedOutput output) throws Exception {
		String ip = newIp();

		mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, "ytca_wrong").with(fromIp(ip)));

		assertThat(output.getAll()).contains("[admin] 운영자 키 인증에 실패했다. clientIp=" + ip);
	}

	@Test
	@Verification("admin-033")
	@DisplayName("기능 권한으로 거부된 요청도 그 운영자로 감사 기록에 남는다")
	void 권한_거부도_감사_기록에_남는다() throws Exception {
		AdminKeyIssueResult operator = createOperator();

		admin(get(MEMBERS_PATH), operator.key());

		assertThat(audits()).singleElement().satisfies(row -> assertThat(row)
			.containsEntry("account_id", operator.accountId())
			.containsEntry("result", "FORBIDDEN")
			.containsEntry("http_status", 403));
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 운영자 계정을 폐기하면 400 이고 그 계정은 그대로 쓴다")
	void 사유_없는_폐기는_거부된다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		enable(operator, MEMBER_VIEW);

		ResultActions result = admin(post("/api/v1/admin/accounts/{id}/revoke", operator.accountId())
			.contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}"), master.key());

		assertRejected(result, ErrorType.INVALID_REQUEST);
		admin(get(MEMBERS_PATH), operator.key()).andExpect(status().isOk());
	}

	@Test
	@Verification("admin-023")
	@DisplayName("본문이 JSON null 인 운영자 기능은 400 이고 실행되지 않는다")
	void 본문이_null_이면_실행되지_않는다() throws Exception {
		ResultActions result = admin(post(NOTE_PATH, 42).contentType(MediaType.APPLICATION_JSON).content("null"),
			master.key());

		assertRejected(result, ErrorType.INVALID_REQUEST);
		assertThat(NOTES.get()).isZero();
	}

	@Test
	@Verification("admin-023")
	@DisplayName("사유 없이 데이터를 바꾸는 기능을 부르면 400 이고 기능은 실행되지 않는다")
	void 사유_없는_기능은_실행되지_않는다() throws Exception {
		ResultActions result = admin(post(NOTE_PATH, 42).contentType(MediaType.APPLICATION_JSON).content("{}"),
			master.key());

		assertRejected(result, ErrorType.INVALID_REQUEST);
		assertThat(NOTES.get()).isZero();
	}

	@Test
	@Verification("admin-011")
	@DisplayName("키가 없으면 없는 경로 · 틀린 메서드 · 틀린 본문 · 사전 요청도 모두 같은 401 본문이다 — 경로와 필드 단서가 없다")
	void 키가_없으면_어떤_요청이든_같은_401_이다() throws Exception {
		String base = bodyOf(mockMvc.perform(get(MEMBERS_PATH).with(fromNewIp())), 401);

		List<String> bodies = List.of(
			bodyOf(mockMvc.perform(get("/api/v1/admin/no-such-path").with(fromNewIp())), 401),
			bodyOf(mockMvc.perform(delete("/api/v1/admin/accounts").with(fromNewIp())), 401),
			bodyOf(mockMvc.perform(post("/api/v1/admin/accounts").contentType(MediaType.APPLICATION_JSON)
				.content("{\"grade\":\"NOPE\"}").with(fromNewIp())), 401),
			bodyOf(mockMvc.perform(post(NOTE_PATH, "not-a-number").contentType(MediaType.APPLICATION_JSON)
				.content("{").with(fromNewIp())), 401),
			bodyOf(mockMvc.perform(options("/api/v1/admin/accounts").header("Origin", "http://localhost:5173")
				.header("Access-Control-Request-Method", "POST").with(fromNewIp())), 401));

		assertThat(bodies).containsOnly(base);
		assertThat(base).doesNotContain("accounts", "grade", "\"data\":\"");
	}

	@Test
	@Verification("admin-015")
	@DisplayName("틀린 메서드 · 없는 경로로 낸 키 실패도 실패 횟수에 들어간다")
	void 틀린_메서드의_인증_실패도_센다() throws Exception {
		String ip = newIp();
		for (int i = 0; i < 11; i++) {
			mockMvc.perform(delete("/api/v1/admin/no-such-path").header(ADMIN_KEY, "ytca_wrong").with(fromIp(ip)));
		}

		ResultActions result = mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, master.key()).with(fromIp(ip)));

		assertRejected(result, ErrorType.TOO_MANY_AUTH_FAILURES);
	}

	@Test
	@Verification("admin-021")
	@DisplayName("인증된 운영자의 틀린 메서드 요청도 실패 결과로 감사 기록에 남는다")
	void 인증된_틀린_메서드도_감사_기록에_남는다() throws Exception {
		admin(delete("/api/v1/admin/accounts"), master.key()).andExpect(status().isMethodNotAllowed());

		assertThat(audits()).singleElement().satisfies(row -> assertThat(row)
			.containsEntry("account_id", master.accountId())
			.containsEntry("result", "FAILED")
			.containsEntry("http_status", 405));
	}

	@Test
	@Verification({"admin-011", "admin-014", "admin-015"})
	@DisplayName("401 · 403 · 429 의 본문과 헤더에는 운영자 키 · 헤더 이름 · 키 형식 · 계정 상태 단서가 없다")
	void 거부_응답에는_단서가_없다() throws Exception {
		AdminKeyIssueResult revoked = createOperator();
		accountService.revoke(revoked.accountId());
		AdminKeyIssueResult operator = createOperator();
		String ip = newIp();
		for (int i = 0; i < 11; i++) {
			mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, "ytca_wrong").with(fromIp(ip)));
		}

		List<MvcResult> rejected = List.of(
			admin(get(MEMBERS_PATH), revoked.key()).andReturn(),
			admin(get(MEMBERS_PATH), operator.key()).andReturn(),
			mockMvc.perform(get(MEMBERS_PATH).header(ADMIN_KEY, master.key()).with(fromIp(ip))).andReturn());

		assertThat(rejected).extracting(found -> found.getResponse().getStatus()).containsExactly(401, 403, 429);
		assertThat(rejected).allSatisfy(found -> {
			assertThat(found.getResponse().getContentAsString())
				.doesNotContain(ADMIN_KEY, "ytca", "운영자", "폐기", "키", "MASTER", "OPERATOR", MEMBER_VIEW);
			assertThat(found.getResponse().getHeaderNames()).doesNotContain(HttpHeaders.WWW_AUTHENTICATE);
			assertThat(found.getResponse().getHeaderNames().stream()
				.map(name -> name + "=" + found.getResponse().getHeader(name)))
				.noneMatch(header -> header.contains("Admin") || header.contains("ytca"));
		});
	}

	@Test
	@Verification("admin-023")
	@DisplayName("데이터를 바꾸는 모든 운영자 엔드포인트는 사유가 없으면 400 이고 저장소의 운영자 계정 · 기능 권한이 그대로다")
	void 바꾸는_엔드포인트는_모두_사유가_없으면_거부된다() throws Exception {
		AdminKeyIssueResult operator = createOperator();
		enable(operator, MEMBER_VIEW);
		List<Map<String, Object>> accountsBefore = rows("admin_accounts");
		List<Map<String, Object>> permissionsBefore = rows("admin_permissions");
		List<String> mutating = mutatingAdminPaths();

		for (String template : mutating) {
			String path = template.replace("{accountId}", String.valueOf(operator.accountId()))
				.replace("{feature}", MEMBER_VIEW).replaceAll("\\{[^}]+}", "1");
			HttpMethod method = HttpMethod.valueOf(mutatingMethodOf(template).name());
			for (String body : List.of("{}", "{\"reason\":\" \"}")) {
				assertRejected(admin(request(method, path).contentType(MediaType.APPLICATION_JSON).content(body),
					master.key()), ErrorType.INVALID_REQUEST);
			}
		}

		assertThat(mutating).contains("/api/v1/admin/accounts", "/api/v1/admin/accounts/{accountId}/key",
			"/api/v1/admin/accounts/{accountId}/revoke", "/api/v1/admin/accounts/{accountId}/grade",
			"/api/v1/admin/accounts/{accountId}/permissions/{feature}");
		assertThat(rows("admin_accounts")).isEqualTo(accountsBefore);
		assertThat(rows("admin_permissions")).isEqualTo(permissionsBefore);
		assertThat(NOTES.get()).isZero();
	}

	@Test
	@Verification("admin-032")
	@DisplayName("MASTER 에서 OPERATOR 로 바뀐 계정은 예전에 켜져 있던 기능도 다시 켜 주기 전까지 403 이다")
	void 강등되면_예전_기능도_못_쓴다() throws Exception {
		AdminKeyIssueResult account = createOperator();
		enable(account, MEMBER_VIEW);
		changeGrade(account, "MASTER");

		changeGrade(account, "OPERATOR");

		assertRejected(admin(get(MEMBERS_PATH), account.key()), ErrorType.FORBIDDEN);
		enable(account, MEMBER_VIEW);
		admin(get(MEMBERS_PATH), account.key()).andExpect(status().isOk());
	}

	@Test
	@Verification("admin-021")
	@DisplayName("계정 생성의 감사 대상은 새 계정과 등급이고 키 원문은 없다")
	void 계정_생성의_대상은_새_계정이다() throws Exception {
		String key = createViaApi("OPERATOR");

		assertThat(audits()).singleElement().satisfies(row -> {
			assertThat((String) row.get("target")).matches("accountId=\\d+, grade=OPERATOR");
			assertNoKey(row, key);
		});
	}

	@Test
	@Verification("admin-021")
	@DisplayName("등급 변경의 감사 대상은 계정과 새 등급이다")
	void 등급_변경의_대상은_새_등급이다() throws Exception {
		AdminKeyIssueResult operator = createOperator();

		changeGrade(operator, "MASTER");

		assertThat(audits()).singleElement().extracting(row -> row.get("target"))
			.isEqualTo("accountId=" + operator.accountId() + ", grade=MASTER");
	}

	@Test
	@Verification("admin-021")
	@DisplayName("기능 권한 변경의 감사 대상은 계정 · 기능 키 · 켬 끔이다")
	void 권한_변경의_대상은_기능과_켬_끔이다() throws Exception {
		AdminKeyIssueResult operator = createOperator();

		changePermission(operator, MEMBER_VIEW, false);

		assertThat(audits()).singleElement().extracting(row -> row.get("target"))
			.isEqualTo("accountId=" + operator.accountId() + ", feature=" + MEMBER_VIEW + ", enabled=false");
	}

	@Test
	@Verification("admin-008")
	@DisplayName("쿼리 · 본문 · Authorization 에 실은 운영자 키는 인증으로 받지 않는다")
	void 전용_헤더가_아닌_곳의_키는_받지_않는다() throws Exception {
		assertRejected(mockMvc.perform(get(MEMBERS_PATH).queryParam(ADMIN_KEY, master.key())
			.queryParam("key", master.key()).with(fromNewIp())), ErrorType.UNAUTHORIZED);
		assertRejected(mockMvc.perform(post(NOTE_PATH, 1).contentType(MediaType.APPLICATION_JSON)
			.content("{\"reason\":\"r\",\"key\":\"" + master.key() + "\"}").with(fromNewIp())), ErrorType.UNAUTHORIZED);
		assertRejected(mockMvc.perform(get(MEMBERS_PATH).header(HttpHeaders.AUTHORIZATION, master.key())
			.with(fromNewIp())), ErrorType.UNAUTHORIZED);
		assertRejected(mockMvc.perform(get(MEMBERS_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + master.key())
			.with(fromNewIp())), ErrorType.UNAUTHORIZED);
	}

	@Test
	@Verification("admin-009")
	@DisplayName("발급 · 사용 · 인증 실패 어디에서도 로그와 오류 응답에 키 원문이 남지 않는다")
	void 키_원문은_로그와_오류에_없다(CapturedOutput output) throws Exception {
		String issued = createViaApi("OPERATOR");
		admin(get(MEMBERS_PATH), issued);
		String presented = "ytca_presentedWrongKey000000000000000000000000";

		String error = bodyOf(admin(get(MEMBERS_PATH), presented), 401);

		assertThat(error).doesNotContain(presented);
		assertThat(output.getAll()).doesNotContain(issued, presented, master.key());
	}

	private void changeGrade(AdminKeyIssueResult account, String grade) throws Exception {
		admin(put("/api/v1/admin/accounts/{id}/grade", account.accountId()).contentType(MediaType.APPLICATION_JSON)
			.content("{\"grade\":\"" + grade + "\",\"reason\":\"등급 조정\"}"), master.key())
			.andExpect(status().isNoContent());
	}

	private List<String> mutatingAdminPaths() {
		return handlerMapping.getHandlerMethods().keySet().stream()
			.filter(info -> !info.getMethodsCondition().getMethods().contains(RequestMethod.GET))
			.flatMap(info -> info.getPatternValues().stream())
			.filter(pattern -> pattern.startsWith("/api/v1/admin/"))
			.toList();
	}

	private RequestMethod mutatingMethodOf(String pattern) {
		return handlerMapping.getHandlerMethods().keySet().stream()
			.filter(info -> info.getPatternValues().contains(pattern))
			.flatMap(info -> info.getMethodsCondition().getMethods().stream())
			.filter(method -> method != RequestMethod.GET)
			.findFirst()
			.orElseThrow();
	}

	private AdminKeyIssueResult createOperator() {
		return accountService.create(new AdminAccountCreation("operator-" + newIp(), AdminGrade.OPERATOR));
	}

	private String createViaApi(String grade) throws Exception {
		MvcResult created = admin(post("/api/v1/admin/accounts").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"partner\",\"grade\":\"" + grade + "\",\"reason\":\"동료 합류\"}"), master.key())
			.andExpect(status().isOk()).andReturn();
		return JsonPath.read(created.getResponse().getContentAsString(), "$.data.key");
	}

	private void enable(AdminKeyIssueResult operator, String feature) throws Exception {
		changePermission(operator, feature, true).andExpect(status().isNoContent());
	}

	private ResultActions changePermission(AdminKeyIssueResult operator, String feature, boolean enabled)
			throws Exception {
		return admin(put("/api/v1/admin/accounts/{id}/permissions/{feature}", operator.accountId(), feature)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"enabled\":" + enabled + ",\"reason\":\"권한 조정\"}"), master.key());
	}

	private ResultActions admin(MockHttpServletRequestBuilder request, String key) throws Exception {
		return mockMvc.perform(request.header(ADMIN_KEY, key).with(fromNewIp()));
	}

	private static RequestPostProcessor fromNewIp() {
		return fromIp(newIp());
	}

	private static RequestPostProcessor fromIp(String ip) {
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}

	private static String newIp() {
		int n = IP_SEQ.incrementAndGet();
		return "192.0." + (2 + n / 250) + "." + (n % 250 + 1);
	}

	private static String bodyOf(ResultActions result, int status) throws Exception {
		return result.andExpect(status().is(status)).andReturn().getResponse().getContentAsString();
	}

	private static void assertRejected(ResultActions result, ErrorType errorType) throws Exception {
		result.andExpect(status().is(errorType.getStatus()))
			.andExpect(jsonPath("$.error.code").value(errorType.getCode()));
	}

	private static void assertNoKey(Map<String, Object> row, String key) {
		String random = key.substring("ytca_".length());
		assertThat(row.values()).noneMatch(value -> String.valueOf(value).contains(random));
	}

	private List<Map<String, Object>> audits() throws SQLException {
		return rows("admin_audits");
	}

	private List<Map<String, Object>> rows(String table) throws SQLException {
		try (Connection connection = dataSource.getConnection();
				Statement statement = connection.createStatement();
				ResultSet resultSet = statement.executeQuery("select * from " + table)) {
			ResultSetMetaData metaData = resultSet.getMetaData();
			List<Map<String, Object>> rows = new ArrayList<>();
			while (resultSet.next()) {
				Map<String, Object> row = new LinkedHashMap<>();
				for (int i = 1; i <= metaData.getColumnCount(); i++) {
					row.put(metaData.getColumnLabel(i).toLowerCase(Locale.ROOT), resultSet.getObject(i));
				}
				rows.add(row);
			}
			return rows;
		}
	}

	private void execute(String sql) throws SQLException {
		try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
			statement.executeUpdate(sql);
		}
	}
}
