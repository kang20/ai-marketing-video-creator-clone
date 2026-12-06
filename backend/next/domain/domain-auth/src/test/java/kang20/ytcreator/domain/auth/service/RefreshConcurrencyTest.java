package kang20.ytcreator.domain.auth.service;

import kang20.ytcreator.domain.auth.model.TokenPair;
import static org.assertj.core.api.Assertions.assertThat;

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
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class RefreshConcurrencyTest extends ContextTest {

	private static final int THREADS = 8;

	@Autowired
	private AuthService authService;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenWriter refreshTokenWriter;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("auth-031")
	@DisplayName("같은 refresh 동시 N회 제출은 정확히 한 번만 성공하고 나머지는 전부 AUTH_005 다")
	void 같은_refresh_동시_제출은_한쪽만_성공한다() throws Exception {
		String contested = loginRefreshToken("refresh-race");

		RaceOutcome outcome = raceRefresh(contested);

		assertThat(outcome.winners()).hasSize(1);
		assertThat(outcome.failures())
			.hasSize(THREADS - 1)
			.allSatisfy(RefreshConcurrencyTest::assertAuth005);
	}

	@Test
	@Verification("auth-031")
	@DisplayName("같은 refresh 동시 제출이 끝나면 경쟁 대상 refresh 는 폐기돼 있다")
	void 동시_제출_뒤_경쟁_대상은_폐기돼_있다() throws Exception {
		String contested = loginRefreshToken("refresh-race-revoked");

		raceRefresh(contested);

		assertThat(refreshTokenRepository.findByTokenHash(refreshTokenWriter.hash(contested)))
			.hasValueSatisfying(row -> assertThat(row.getRevokedAt()).isNotNull());
	}

	@Test
	@Verification("auth-031")
	@DisplayName("같은 refresh 동시 제출이 끝나면 활성 refresh 는 많아야 하나다")
	void 동시_제출_뒤_활성_refresh_는_많아야_하나다() throws Exception {
		String contested = loginRefreshToken("refresh-race-active");

		raceRefresh(contested);

		assertThat(refreshTokenRepository.findAll())
			.filteredOn(token -> token.getRevokedAt() == null)
			.hasSizeLessThanOrEqualTo(1);
	}

	@Test
	@Verification("auth-031")
	@DisplayName("같은 refresh 동시 제출의 승자는 access 와 경쟁 대상과 다른 새 refresh 를 받는다")
	void 동시_제출의_승자는_새_쌍을_받는다() throws Exception {
		String contested = loginRefreshToken("refresh-race-winner");

		RaceOutcome outcome = raceRefresh(contested);

		assertThat(outcome.winners()).singleElement().satisfies(winner -> {
			assertThat(winner.accessToken()).isNotBlank();
			assertThat(winner.refreshToken()).isNotBlank().isNotEqualTo(contested);
		});
	}

	@Test
	@DisplayName("이 테스트는 트랜잭션 밖에서 refresh 를 부른다")
	void 트랜잭션_밖에서_호출한다() {
		boolean active = TransactionSynchronizationManager.isActualTransactionActive();

		assertThat(active).isFalse();
	}

	private String loginRefreshToken(String label) {
		return authService.loginByCode(AnonymousKeyFixture.unique(label)).refreshToken();
	}

	private RaceOutcome raceRefresh(String refreshToken) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CyclicBarrier gate = new CyclicBarrier(THREADS);
		List<Future<TokenPair>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < THREADS; i++) {
				futures.add(pool.submit(() -> {
					awaitGate(gate);
					return authService.refresh(refreshToken);
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		List<TokenPair> winners = new ArrayList<>();
		List<Throwable> failures = new ArrayList<>();
		for (Future<TokenPair> future : futures) {
			try {
				winners.add(future.get());
			} catch (ExecutionException e) {
				failures.add(e.getCause());
			}
		}
		return new RaceOutcome(winners, failures);
	}

	private static void assertAuth005(Throwable thrown) {
		assertThat(thrown)
			.isInstanceOf(CoreException.class)
			.extracting(error -> ((CoreException) error).getErrorType())
			.isEqualTo(ErrorType.INVALID_REFRESH_TOKEN);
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

	private record RaceOutcome(List<TokenPair> winners, List<Throwable> failures) {
	}
}
