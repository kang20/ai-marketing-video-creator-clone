package kang20.ytcreator.domain.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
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
import kang20.ytcreator.domain.entitlement.service.EntitlementService;
import kang20.ytcreator.domain.payment.model.GrantResult;
import kang20.ytcreator.domain.payment.model.TossOrderStatus;
import kang20.ytcreator.domain.payment.model.TossOrderStatus.OrderStatus;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.payment.PaymentEntity;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class PaymentConcurrencyTest extends ContextTest {

	private static final int THREADS = 8;

	private static final String ORDER_ID = "13c9a1ff-2baa-4495-bbfa-a0826ba8c7c0";

	private static final UserContext OWNER = new UserContext(42L);

	private static final UserContext OTHER = new UserContext(99L);

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private PaymentRepository paymentRepository;

	@MockitoBean
	private EntitlementService entitlementService;

	@MockitoBean
	private TossOrderClient tossOrderClient;

	@BeforeEach
	void clean() {
		paymentRepository.deleteAll();
		when(tossOrderClient.statusOf(any())).thenReturn(TossOrderStatus.of(OrderStatus.PURCHASED.name(), "test.one-time"));
	}

	@Test
	@Verification("payment-011")
	@DisplayName("같은 주문에 동시 지급이 몰려도 원장은 한 행이고 전원이 같은 결과로 수렴한다")
	void 동시_지급은_원장_한_행으로_수렴한다() throws Exception {
		race(nCopies(OWNER));

		assertThat(paymentRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("payment-011")
	@DisplayName("같은 주문에 동시 지급이 몰리면 모든 요청이 같은 성공 응답을 받는다")
	void 동시_지급은_모두_같은_성공을_받는다() throws Exception {
		List<Object> outcomes = race(nCopies(OWNER));

		assertThat(outcomes).hasSize(THREADS).containsOnly(new GrantResult(true, ORDER_ID, ProductType.CREDIT));
	}

	@Test
	@Verification("payment-033")
	@DisplayName("같은 주문에 동시 지급이 몰려도 이용권 지급은 한 번만 요청한다")
	void 동시_지급은_이용권_지급을_한_번만_요청한다() throws Exception {
		race(nCopies(OWNER));

		verify(entitlementService, times(1)).grant(anyLong(), any(ProductType.class), anyString());
	}

	@Test
	@Verification("payment-013")
	@DisplayName("서로 다른 사용자가 같은 주문에 동시에 몰리면 한 명만 소유자가 되고 나머지는 거부된다")
	void 동시_선점은_한_명만_소유자가_된다() throws Exception {
		List<UserContext> claimants = List.of(OWNER, OWNER, OWNER, OWNER, OTHER, OTHER, OTHER, OTHER);

		List<Object> outcomes = race(claimants);

		Long winner = paymentRepository.findByOrderId(ORDER_ID).map(PaymentEntity::getUserId).orElseThrow();
		long claimsByWinner = claimants.stream().filter(claimant -> claimant.userId().equals(winner)).count();
		assertThat(outcomes).filteredOn(GrantResult.class::isInstance).hasSize((int) claimsByWinner);
		assertThat(outcomes).filteredOn(CoreException.class::isInstance)
			.hasSize(claimants.size() - (int) claimsByWinner)
			.allSatisfy(rejected -> assertThat(((CoreException) rejected).getErrorType())
				.isEqualTo(ErrorType.ORDER_OWNED_BY_OTHER));
	}

	private static List<UserContext> nCopies(UserContext user) {
		return Collections.nCopies(THREADS, user);
	}

	private List<Object> race(List<UserContext> claimants) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(claimants.size());
		CyclicBarrier gate = new CyclicBarrier(claimants.size());
		List<Future<Object>> futures = new ArrayList<>();
		try {
			for (UserContext claimant : claimants) {
				futures.add(pool.submit(() -> {
					awaitGate(gate);
					try {
						return (Object) paymentService.grant(claimant, ORDER_ID);
					} catch (CoreException rejected) {
						return rejected;
					}
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		List<Object> outcomes = new ArrayList<>();
		for (Future<Object> future : futures) {
			try {
				outcomes.add(future.get());
			} catch (ExecutionException e) {
				fail("동시 지급이 비즈니스 거부가 아닌 예외로 끝났다", e.getCause());
			}
		}
		return outcomes;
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
