package kang20.ytcreator.domain.credit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class CreditConcurrencyTest extends ContextTest {

	private static final int THREADS = 16;

	@Autowired
	private CreditService creditService;

	@Autowired
	private CreditBalanceRepository creditBalanceRepository;

	@Autowired
	private CreditHistoryRepository creditHistoryRepository;

	private Long user;

	@BeforeEach
	void clean() {
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		user = CreditFixture.newUserId();
		CreditFixture.openBalance(creditBalanceRepository, user);
	}

	@Test
	@Verification({"credit-003", "credit-028"})
	@DisplayName("동시 첫 지급 경쟁 — 한 행으로 수렴하고 잔량은 호출 수와 같다")
	void 동시_지급_경쟁() throws InterruptedException {
		race(user, THREADS);

		List<CreditBalanceEntity> rows = creditBalanceRepository.findAll();

		assertThat(rows).singleElement().extracting(CreditBalanceEntity::getBalance).isEqualTo((long) THREADS);
	}

	@Test
	@Verification({"credit-003", "credit-014"})
	@DisplayName("같은 사용자의 지급이 동시에 여러 건 와도 지급 건수만큼 지급 이력이 남는다")
	void 동시_지급은_건수만큼_이력을_남긴다() throws InterruptedException {
		race(user, THREADS);

		assertThat(creditHistoryRepository.findAllByUserId(user)).hasSize(THREADS);
	}

	private void race(Long userId, int threads) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CyclicBarrier gate = new CyclicBarrier(threads);
		List<Future<?>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < threads; i++) {
				String orderId = CreditFixture.orderId("race");
				futures.add(pool.submit(() -> {
					awaitGate(gate);
					creditService.grant(userId, orderId);
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		for (Future<?> future : futures) {
			try {
				future.get();
			} catch (ExecutionException e) {
				fail("동시 지급이 예외로 끝났다", e.getCause());
			}
		}
	}

	private static void awaitGate(CyclicBarrier gate) {
		try {
			gate.await(30, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		} catch (BrokenBarrierException | TimeoutException e) {
			throw new IllegalStateException(e);
		}
	}
}
