package kang20.ytcreator.domain.subscription.service;

import static kang20.ytcreator.domain.subscription.SubscriptionFixture.AUTH_HEADER;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.recheck;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.snapshot;
import static kang20.ytcreator.domain.subscription.SubscriptionFixture.statusChanged;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.ACTIVE;
import static kang20.ytcreator.model.subscription.SubscriptionStatus.EXPIRED;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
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
import java.util.function.IntConsumer;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.subscription.SubscriptionFixture;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class SubscriptionConcurrencyTest extends ContextTest {

	private static final int THREADS = 8;

	private static final LocalDateTime BASE = LocalDateTime.of(2026, 9, 1, 0, 0);

	@Autowired
	private SubscriptionService subscriptionService;

	@Autowired
	private SubscriptionStatusService subscriptionStatusService;

	@Autowired
	private SubscriptionRepository subscriptionRepository;

	private UserContext user;

	private String order;

	@BeforeEach
	void clean() {
		subscriptionRepository.deleteAll();
		user = new UserContext(SubscriptionFixture.newUserId());
		order = SubscriptionFixture.orderId("race");
	}

	@Test
	@Verification({"subscription-021", "subscription-057"})
	@DisplayName("S8 — 여러 웹훅이 동시에 도착해도 최종 상태는 가장 나중 발생분으로 수렴한다")
	void 동시_웹훅은_가장_나중_발생분으로_수렴한다() throws InterruptedException {
		subscriptionService.grant(user.userId(), order);

		List<Throwable> failures = race(THREADS, index -> receive(index));

		assertThat(failures).isEmpty();
		assertConverged(THREADS - 1);
	}

	@Test
	@Verification({"subscription-021", "subscription-057"})
	@DisplayName("S8 — 최신 웹훅이 먼저 반영된 뒤 과거 웹훅이 동시에 몰려와도 되감기지 않는다")
	void 과거_웹훅이_몰려와도_되감기지_않는다() throws InterruptedException {
		subscriptionService.grant(user.userId(), order);
		receive(THREADS - 1);

		List<Throwable> failures = race(THREADS - 1, index -> receive(index));

		assertThat(failures).isEmpty();
		assertConverged(THREADS - 1);
	}

	@Test
	@Verification({"subscription-041", "subscription-057"})
	@DisplayName("S16 — 재확인과 지각 웹훅이 동시에 와도 정본(웹훅)이 이긴다")
	void 재확인과_지각_웹훅은_웹훅이_이긴다() throws InterruptedException {
		subscriptionService.grant(user.userId(), order);
		LocalDateTime pastExpiry = LocalDateTime.now().minusDays(10).withNano(0);
		subscriptionStatusService.handleWebhook(AUTH_HEADER, statusChanged(order, occurredAt(0), null,
			snapshot(ACTIVE, pastExpiry, true)));

		List<Throwable> failures = race(2, index -> {
			if (index == 0) {
				subscriptionStatusService.recheck(user, recheck(order, ACTIVE, LocalDateTime.now().plusDays(30), true));
			} else {
				subscriptionStatusService.handleWebhook(AUTH_HEADER, statusChanged(order, occurredAt(1), null,
					snapshot(EXPIRED, pastExpiry, false)));
			}
		});

		assertThat(failures).isEmpty();
		assertThat(theOnlyRow())
			.extracting(SubscriptionEntity::getSubscriptionStatus, SubscriptionEntity::getLastWebhookOccurredAt)
			.containsExactly(EXPIRED, occurredAt(1));
	}

	@Test
	@Verification("subscription-004")
	@DisplayName("같은 주문의 동시 개시는 한 행으로 수렴하고 진 쪽은 실패한다")
	void 같은_주문의_동시_개시는_한_행이다() throws InterruptedException {
		List<Throwable> failures = race(THREADS, index -> subscriptionService.grant(user.userId(), order));

		assertThat(subscriptionRepository.findAll()).singleElement()
			.extracting(SubscriptionEntity::getOrderId).isEqualTo(order);
		assertThat(failures).hasSize(THREADS - 1);
	}

	@Test
	@Verification("subscription-006")
	@DisplayName("S5 — 같은 사용자가 다른 주문으로 동시에 몰리면 전부 열린다 — 주문이 다르면 계약도 다르다")
	void 다른_주문의_동시_개시는_전부_열린다() throws InterruptedException {
		List<String> orders = new ArrayList<>();
		for (int i = 0; i < THREADS; i++) {
			orders.add(SubscriptionFixture.orderId("race-distinct"));
		}

		List<Throwable> failures = race(THREADS, index -> subscriptionService.grant(user.userId(), orders.get(index)));

		assertThat(failures).isEmpty();
		assertThat(subscriptionRepository.findAllByUserId(user.userId())).hasSize(THREADS);
	}

	private void receive(int index) {
		subscriptionStatusService.handleWebhook(AUTH_HEADER, statusChanged(order, occurredAt(index), null,
			snapshot(ACTIVE, expiresAt(index), true)));
	}

	private void assertConverged(int latest) {
		assertThat(theOnlyRow())
			.extracting(SubscriptionEntity::getLastWebhookOccurredAt, SubscriptionEntity::getExpiresAt)
			.containsExactly(occurredAt(latest), expiresAt(latest));
	}

	private SubscriptionEntity theOnlyRow() {
		List<SubscriptionEntity> rows = subscriptionRepository.findAll();
		assertThat(rows).hasSize(1);
		return rows.get(0);
	}

	private static LocalDateTime occurredAt(int index) {
		return BASE.plusMinutes(index);
	}

	private static LocalDateTime expiresAt(int index) {
		return BASE.plusDays(30L + index);
	}

	private static List<Throwable> race(int threads, IntConsumer call) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CyclicBarrier gate = new CyclicBarrier(threads);
		List<Future<?>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < threads; i++) {
				int index = i;
				futures.add(pool.submit(() -> {
					awaitGate(gate);
					call.accept(index);
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		List<Throwable> failures = new ArrayList<>();
		for (Future<?> future : futures) {
			try {
				future.get();
			} catch (ExecutionException e) {
				failures.add(e.getCause());
			}
		}
		return failures;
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
