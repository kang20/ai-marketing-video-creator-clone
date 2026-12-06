package kang20.ytcreator.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminCreditGrant;
import kang20.ytcreator.domain.admin.service.AdminCreditService;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.domain.credit.service.CreditCountService;
import kang20.ytcreator.domain.credit.service.CreditService;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {
	"storage.datasource.core.maximum-pool-size=40",
	"storage.datasource.core.jdbc-url=jdbc:h2:mem:adminconcurrency;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000"
})
class AdminCreditConcurrencyTest extends ContextTest {

	private static final AdminAccount OPERATOR = new AdminAccount(7L, "partner", AdminGrade.OPERATOR);

	private static final int EACH = 6;

	private static final int MANUAL_COUNT = 2;

	private static final int SIGNUP = 3;

	private static final int OPENING = SIGNUP + 10;

	@Autowired
	private AdminCreditService adminCreditService;

	@Autowired
	private CreditService creditService;

	@Autowired
	private CreditCountService creditCountService;

	@Autowired
	private AuthService authService;

	private Long userId;

	@BeforeEach
	void openUser() {
		userId = authService.loginByCode(AnonymousKeyFixture.unique("admin-concurrency")).userId();
		adminCreditService.grant(OPERATOR, userId, OPENING - SIGNUP);
	}

	@Test
	@Verification("admin-064")
	@DisplayName("수동 지급 · 주문 지급 · 차감이 동시에 와도 잔고는 반영한 만큼만 바뀐다")
	void 수동_지급과_주문_지급과_차감이_동시에_와도_잔고가_맞다() throws Exception {
		List<Callable<Object>> tasks = new ArrayList<>();
		for (int i = 0; i < EACH; i++) {
			tasks.add(() -> adminCreditService.grant(OPERATOR, userId, MANUAL_COUNT));
			tasks.add(() -> {
				creditService.grant(userId, UUID.randomUUID().toString());
				return null;
			});
			tasks.add(() -> creditCountService.decrement(userId));
		}

		List<Object> outcomes = runTogether(tasks);

		long decremented = outcomes.stream().filter(Boolean.TRUE::equals).count();
		assertThat(decremented).isEqualTo(EACH);
		assertThat(creditCountService.balance(userId)).isEqualTo(OPENING + EACH * MANUAL_COUNT + EACH - decremented);
	}

	@Test
	@Verification("admin-064")
	@DisplayName("수동 지급과 주문 지급이 동시에 와도 마지막 지급 이력의 지급 후 잔고는 잔고와 같다")
	void 수동_지급과_주문_지급이_동시에_와도_마지막_이력이_잔고와_맞다() throws Exception {
		List<Callable<Object>> tasks = new ArrayList<>();
		for (int i = 0; i < EACH; i++) {
			tasks.add(() -> adminCreditService.grant(OPERATOR, userId, MANUAL_COUNT));
			tasks.add(() -> {
				creditService.grant(userId, UUID.randomUUID().toString());
				return null;
			});
		}

		runTogether(tasks);

		AdminCreditGrant last = adminCreditService.find(userId).grants().get(0);
		assertThat(last.afterBalance()).isEqualTo(creditCountService.balance(userId))
			.isEqualTo(OPENING + EACH * MANUAL_COUNT + EACH);
	}

	private static List<Object> runTogether(List<Callable<Object>> tasks) throws InterruptedException {
		CyclicBarrier barrier = new CyclicBarrier(tasks.size());
		ExecutorService executor = Executors.newFixedThreadPool(tasks.size());
		try {
			List<Future<Object>> futures = new ArrayList<>();
			for (Callable<Object> task : tasks) {
				futures.add(executor.submit(() -> {
					barrier.await();
					return task.call();
				}));
			}
			List<Object> outcomes = new ArrayList<>();
			for (Future<Object> future : futures) {
				try {
					outcomes.add(future.get());
				} catch (ExecutionException e) {
					fail("동시 지급 · 차감이 예상 밖으로 실패했다", e.getCause());
				}
			}
			return outcomes;
		} finally {
			executor.shutdownNow();
		}
	}
}
