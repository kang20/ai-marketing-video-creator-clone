package kang20.ytcreator.domain.auth.service;

import kang20.ytcreator.domain.auth.model.LoginResult;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=40")
class AuthConcurrencyTest extends ContextTest {

	private static final int THREADS = 16;

	@Autowired
	private AuthService authService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("auth-003")
	@DisplayName("같은 익명키로 동시에 로그인해도 사용자는 정확히 하나이고 newUser=true 는 한 번뿐이다")
	void 같은_익명키_동시_로그인은_사용자_하나만_만든다() throws Exception {
		String key = AnonymousKeyFixture.unique("race");

		List<LoginResult> results = raceLogin(key, THREADS);

		assertThat(results).filteredOn(LoginResult::newUser).hasSize(1);
		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("auth-018")
	@DisplayName("같은 익명키로 동시에 로그인하면 호출마다 서로 다른 refresh 를 받는다")
	void 동시_로그인은_호출마다_다른_refresh_를_받는다() throws Exception {
		String key = AnonymousKeyFixture.unique("race-refresh");

		List<LoginResult> results = raceLogin(key, THREADS);

		assertThat(results)
			.extracting(LoginResult::refreshToken)
			.hasSize(THREADS)
			.doesNotHaveDuplicates();
	}

	@Test
	@Verification("auth-018")
	@DisplayName("같은 익명키로 동시에 로그인하면 호출 수만큼 refresh 가 저장된다")
	void 동시_로그인은_호출_수만큼_refresh_를_저장한다() throws Exception {
		String key = AnonymousKeyFixture.unique("race-refresh-stored");

		raceLogin(key, THREADS);

		assertThat(refreshTokenRepository.count()).isEqualTo(THREADS);
	}

	@Test
	@Verification("auth-005")
	@DisplayName("경쟁에서 진 호출도 예외 없이 승자와 같은 행의 등록 시각을 받는다")
	void 경쟁에서_진_호출도_행의_등록_시각을_받는다() throws Exception {
		String key = AnonymousKeyFixture.unique("race-loser");

		List<LoginResult> results = raceLogin(key, THREADS);

		LocalDateTime rowCreatedAt = storedFor(key).getCreatedAt();
		assertThat(results).filteredOn(login -> !login.newUser())
			.hasSize(THREADS - 1)
			.allSatisfy(login -> assertThat(login.registeredAt()).isEqualTo(rowCreatedAt));
	}

	@Test
	@Verification("auth-003")
	@DisplayName("같은 익명키로 동시에 로그인하면 승자·패자 모두 같은 행의 userId 를 받는다")
	void 동시_로그인은_모두_같은_userId_를_받는다() throws Exception {
		String key = AnonymousKeyFixture.unique("race-user-id");

		List<LoginResult> results = raceLogin(key, THREADS);

		Long rowId = storedFor(key).getId();
		assertThat(results).allSatisfy(login -> assertThat(login.userId()).isEqualTo(rowId));
	}

	@Test
	@Verification("auth-005")
	@DisplayName("동시 등록 경쟁의 승자는 저장된 행의 등록 시각을 받는다")
	void 경쟁의_승자는_행의_등록_시각을_받는다() throws Exception {
		String key = AnonymousKeyFixture.unique("race-winner");

		List<LoginResult> results = raceLogin(key, THREADS);

		LocalDateTime rowCreatedAt = storedFor(key).getCreatedAt();
		assertThat(results).filteredOn(LoginResult::newUser)
			.singleElement()
			.satisfies(winner -> assertThat(winner.registeredAt().truncatedTo(ChronoUnit.MILLIS))
				.isEqualTo(rowCreatedAt.truncatedTo(ChronoUnit.MILLIS)));
	}

	@Test
	@Verification({"auth-002", "auth-003"})
	@DisplayName("이미 등록된 익명키로 동시에 호출하면 전부 newUser=false 이고 사용자 수도 그대로다")
	void 등록된_익명키_동시_호출은_전부_기존_사용자다() throws Exception {
		String key = AnonymousKeyFixture.unique("revisit");
		authService.loginByCode(key);

		List<LoginResult> results = raceLogin(key, THREADS);

		assertThat(results)
			.hasSize(THREADS)
			.noneMatch(LoginResult::newUser);
	}

	@Test
	@Verification({"auth-002", "auth-003"})
	@DisplayName("이미 등록된 익명키로 동시에 호출해도 사용자 수는 늘지 않는다")
	void 등록된_익명키_동시_호출은_사용자를_늘리지_않는다() throws Exception {
		String key = AnonymousKeyFixture.unique("revisit-count");
		authService.loginByCode(key);

		raceLogin(key, THREADS);

		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("auth-004")
	@DisplayName("여러 익명키가 동시에 로그인해도 키마다 사용자는 정확히 하나다")
	void 여러_익명키_동시_로그인은_키마다_사용자_하나다() throws Exception {
		List<String> keys = multiRaceKeys("multi-race");

		raceEach(keys);

		assertThat(userRepository.count()).isEqualTo(keys.size());
	}

	@Test
	@Verification("auth-004")
	@DisplayName("여러 익명키가 동시에 로그인하면 키마다 newUser=true 는 한 번뿐이다")
	void 여러_익명키_동시_로그인은_키마다_신규가_한_번이다() throws Exception {
		List<String> keys = multiRaceKeys("multi-race-new");

		Map<String, List<LoginResult>> resultsByKey = raceEach(keys);

		assertThat(resultsByKey.values())
			.hasSize(keys.size())
			.allSatisfy(results -> assertThat(results).filteredOn(LoginResult::newUser).hasSize(1));
	}

	@Test
	@Verification("auth-015")
	@DisplayName("동시 로그인 경쟁이 나도 운영 레벨(WARN 이상) 로그에 익명키 원문이 남지 않는다")
	void 경쟁_로그에_익명키_원문이_남지_않는다() throws Exception {
		String key = AnonymousKeyFixture.unique("log-race");

		List<String> productionLevel = warnOrAboveDuringRace(key);

		assertThat(productionLevel).noneMatch(message -> message.contains(key));
	}

	@Test
	@DisplayName("동시 등록 경쟁에서 진 사실은 WARN 이상 로그로 남는다")
	void 경쟁에서_진_사실은_로그로_남는다() throws Exception {
		String key = AnonymousKeyFixture.unique("log-race-lost");

		List<String> productionLevel = warnOrAboveDuringRace(key);

		assertThat(productionLevel).anyMatch(message -> message.contains("동시 등록 경쟁에 졌다"));
	}

	@Test
	@Verification("auth-014")
	@DisplayName("동시 등록 경쟁 로그의 익명키는 앞 네 글자만 남기고 가린다")
	void 경쟁_로그의_익명키는_앞_네_글자만_남긴다() throws Exception {
		String key = AnonymousKeyFixture.unique("log-race-mask");

		List<String> productionLevel = warnOrAboveDuringRace(key);

		assertThat(productionLevel).anyMatch(message -> message.contains(key.substring(0, 4) + "***"));
	}

	@Test
	@DisplayName("이 테스트는 트랜잭션 밖에서 login 을 부른다 — §6-4 전제를 스스로 지킨다")
	void 트랜잭션_밖에서_호출한다() {
		boolean active = TransactionSynchronizationManager.isActualTransactionActive();

		assertThat(active).isFalse();
	}

	private UserEntity storedFor(String key) {
		return userRepository.findByAnonymousKey(key).orElseThrow();
	}

	private static List<String> multiRaceKeys(String label) {
		return List.of(
			AnonymousKeyFixture.unique(label + "-1"),
			AnonymousKeyFixture.unique(label + "-2"),
			AnonymousKeyFixture.unique(label + "-3"),
			AnonymousKeyFixture.unique(label + "-4"));
	}

	private Map<String, List<LoginResult>> raceEach(List<String> keys) throws InterruptedException {
		Map<String, List<LoginResult>> resultsByKey = new LinkedHashMap<>();
		for (String key : keys) {
			resultsByKey.put(key, raceLogin(key, 8));
		}
		return resultsByKey;
	}

	private List<String> warnOrAboveDuringRace(String key) throws InterruptedException {
		Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
		ListAppender<ILoggingEvent> appender = new ListAppender<>();
		appender.start();
		root.addAppender(appender);
		try {
			raceLogin(key, THREADS);
		} finally {
			root.detachAppender(appender);
			appender.stop();
		}
		return appender.list.stream()
			.filter(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
			.map(ILoggingEvent::getFormattedMessage)
			.toList();
	}

	private List<LoginResult> raceLogin(String key, int threads) throws InterruptedException {
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CyclicBarrier gate = new CyclicBarrier(threads);
		List<Future<LoginResult>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < threads; i++) {
				futures.add(pool.submit(() -> {
					awaitGate(gate);
					return authService.loginByCode(key);
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

		List<LoginResult> results = new ArrayList<>();
		for (Future<LoginResult> future : futures) {
			try {
				results.add(future.get());
			} catch (ExecutionException e) {
				fail("동시 로그인이 예외로 끝났다", e.getCause());
			}
		}
		return results;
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
