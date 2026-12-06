package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminFixture;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminConcurrencyTest extends ContextTest {

	@Autowired
	private AdminAccountService accountService;

	@Autowired
	private AdminAccountRepository accountRepository;

	@BeforeEach
	void clean() {
		accountRepository.deleteAll();
	}

	@Test
	@Verification("admin-030")
	@DisplayName("MASTER 둘을 동시에 폐기해도 한쪽만 폐기되고 MASTER 하나가 남는다")
	void 동시에_폐기해도_MASTER_하나가_남는다() throws Exception {
		AdminKeyIssueResult first = AdminFixture.master(accountService);
		AdminKeyIssueResult second = AdminFixture.master(accountService);

		List<Object> outcomes = runTogether(
			() -> accountService.revoke(first.accountId()),
			() -> accountService.revoke(second.accountId()));

		assertThat(outcomes).containsExactlyInAnyOrder("ok", ErrorType.ADMIN_LAST_MASTER);
		assertThat(accountRepository.findAll()).filteredOn(account -> account.getGrade() == AdminGrade.MASTER).hasSize(1);
	}

	private static List<Object> runTogether(Runnable... tasks) throws InterruptedException {
		CyclicBarrier barrier = new CyclicBarrier(tasks.length);
		ExecutorService executor = Executors.newFixedThreadPool(tasks.length);
		try {
			List<Future<Object>> futures = new ArrayList<>();
			for (Runnable task : tasks) {
				futures.add(executor.submit(() -> {
					barrier.await();
					try {
						task.run();
						return "ok";
					} catch (CoreException e) {
						return e.getErrorType();
					}
				}));
			}
			List<Object> outcomes = new ArrayList<>();
			for (Future<Object> future : futures) {
				try {
					outcomes.add(future.get());
				} catch (ExecutionException e) {
					fail("동시 폐기가 예상 밖으로 실패했다", e.getCause());
				}
			}
			return outcomes;
		} finally {
			executor.shutdownNow();
		}
	}
}
