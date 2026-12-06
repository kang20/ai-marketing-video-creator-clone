package kang20.ytcreator.domain.entitlement.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.IntFunction;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.domain.entitlement.EntitlementFixture;
import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class EntitlementUsageConcurrencyTest extends ContextTest {

	private static final int THREADS = 16;

	private static final long BALANCE = 5L;

	@Autowired
	private EntitlementUsageService usageService;

	@Autowired
	private EntitlementUsageRepository usageRepository;

	@Autowired
	private CreditBalanceRepository creditBalanceRepository;

	@Autowired
	private CreditHistoryRepository creditHistoryRepository;

	private Long user;

	@BeforeEach
	void clean() {
		usageRepository.deleteAll();
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		user = CreditFixture.newUserId();
		var balance = CreditFixture.openBalance(creditBalanceRepository, user);
		balance.plus(BALANCE);
		creditBalanceRepository.save(balance);
	}

	@Test
	@Verification({"entitlement-033", "credit-008"})
	@DisplayName("같은 사용자의 이용 예약이 동시에 와도 잔고가 음수가 되지 않는다")
	void 동시_이용에도_잔고는_음수가_되지_않는다() throws InterruptedException {
		race(i -> () -> usageService.reserve(user, EntitlementFixture.newUsageKey()));

		assertThat(balanceOf(user)).isZero();
	}

	@Test
	@Verification({"entitlement-034", "credit-008"})
	@DisplayName("같은 사용자의 이용 예약이 동시에 와도 잔고보다 많이 예약되지 않는다")
	void 동시_이용은_잔고만큼만_예약된다() throws InterruptedException {
		int succeeded = race(i -> () -> usageService.reserve(user, EntitlementFixture.newUsageKey()));

		assertThat(succeeded).isEqualTo((int) BALANCE);
		assertThat(usageRepository.findAllByUserId(user)).hasSize((int) BALANCE);
	}

	@Test
	@Verification("entitlement-035")
	@DisplayName("같은 이용 키의 반환이 동시에 와도 한 번만 반영된다")
	void 동시_반환은_한_번만_반영된다() throws InterruptedException {
		Long usageKey = EntitlementFixture.newUsageKey();
		usageService.reserve(user, usageKey);

		race(i -> () -> usageService.release(usageKey));

		assertThat(balanceOf(user)).isEqualTo(BALANCE);
	}

	@Test
	@Verification("entitlement-035")
	@DisplayName("같은 이용 키의 확정과 반환이 동시에 와도 하나만 반영된다")
	void 동시_확정과_반환은_하나만_반영된다() throws InterruptedException {
		Long usageKey = EntitlementFixture.newUsageKey();
		usageService.reserve(user, usageKey);

		race(i -> i % 2 == 0 ? () -> usageService.confirm(usageKey) : () -> usageService.release(usageKey));

		var usage = usageRepository.findByUsageKey(usageKey).orElseThrow();
		long expected = usage.getState() == UsageState.RELEASED ? BALANCE : BALANCE - 1;
		assertThat(balanceOf(user)).isEqualTo(expected);
	}

	private int race(IntFunction<Runnable> task) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CyclicBarrier gate = new CyclicBarrier(THREADS);
		List<Future<Boolean>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < THREADS; i++) {
				Runnable work = task.apply(i);
				Callable<Boolean> attempt = () -> {
					awaitGate(gate);
					try {
						work.run();
						return true;
					} catch (RuntimeException rejected) {
						return false;
					}
				};
				futures.add(pool.submit(attempt));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		int succeeded = 0;
		for (Future<Boolean> future : futures) {
			try {
				if (future.get()) {
					succeeded++;
				}
			} catch (ExecutionException e) {
				throw new IllegalStateException(e.getCause());
			}
		}
		return succeeded;
	}

	private Long balanceOf(Long userId) {
		return creditBalanceRepository.findByUserId(userId).orElseThrow().getBalance();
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
