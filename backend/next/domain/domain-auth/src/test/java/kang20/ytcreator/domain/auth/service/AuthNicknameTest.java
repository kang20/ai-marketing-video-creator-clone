package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.model.auth.UserRegistered;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.event.TransactionalEventListener;

@TestPropertySource(properties = "storage.datasource.core.maximum-pool-size=20")
class AuthNicknameTest extends ContextTest {

	private static final int THREADS = 8;

	@TestConfiguration
	static class CommitProbeConfig {

		@Bean
		CommitProbe commitProbe() {
			return new CommitProbe();
		}
	}

	static class CommitProbe {

		private final List<Long> committed = new CopyOnWriteArrayList<>();

		@TransactionalEventListener
		void on(UserRegistered event) {
			committed.add(event.userId());
		}
	}

	@MockitoSpyBean
	private NicknameGenerator nicknameGenerator;

	@Autowired
	private AuthService authService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private CommitProbe commitProbe;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
		commitProbe.committed.clear();
	}

	@Test
	@Verification({"auth-052", "auth-057"})
	@DisplayName("새 사용자는 등록 때 닉네임을 받고 로그인 결과에 그 닉네임이 담긴다")
	void 새_사용자는_닉네임을_받는다() {
		String key = AnonymousKeyFixture.unique("nick-new");

		LoginResult login = authService.loginByCode(key);

		String stored = storedFor(key).getNickname();
		assertThat(NicknameGeneratorTest.isNickname(stored, 4)).isTrue();
		assertThat(login.nickname()).isEqualTo(stored);
	}

	@Test
	@Verification({"auth-056", "auth-057"})
	@DisplayName("다시 로그인해도 닉네임이 바뀌지 않는다")
	void 다시_로그인해도_닉네임이_같다() {
		String key = AnonymousKeyFixture.unique("nick-relogin");
		LoginResult first = authService.loginByCode(key);

		LoginResult again = authService.loginByCode(key);

		assertThat(again.nickname()).isEqualTo(first.nickname());
	}

	@Test
	@Verification("auth-056")
	@DisplayName("삭제 상태에서 다시 활성이 되어도 닉네임이 바뀌지 않는다")
	void 다시_활성이_되어도_닉네임이_같다() {
		String key = AnonymousKeyFixture.unique("nick-reactivate");
		LoginResult first = authService.loginByCode(key);
		jdbcTemplate.update("update users set status = 'DELETED' where id = ?", first.userId());

		LoginResult relogin = authService.loginByCode(key);

		assertThat(relogin.nickname()).isEqualTo(first.nickname());
	}

	@Test
	@Verification("auth-054")
	@DisplayName("만든 닉네임이 이미 있으면 숫자를 한 자리 늘려 다시 만들고 등록은 성공한다")
	void 닉네임이_겹치면_다시_만든다() {
		String taken = authService.loginByCode(AnonymousKeyFixture.unique("nick-taken")).nickname();
		doReturn(taken).when(nicknameGenerator).generate(0);

		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("nick-retry"));

		assertThat(login.newUser()).isTrue();
		assertThat(NicknameGeneratorTest.isNickname(login.nickname(), 5)).isTrue();
	}

	@Test
	@Verification("auth-061")
	@DisplayName("닉네임 충돌로 실패한 시도는 사용자도 등록 사실 알림도 남기지 않는다")
	void 충돌한_시도는_흔적이_없다() {
		String taken = authService.loginByCode(AnonymousKeyFixture.unique("nick-trace-taken")).nickname();
		commitProbe.committed.clear();
		doReturn(taken).when(nicknameGenerator).generate(0);

		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("nick-trace"));

		assertThat(userRepository.count()).isEqualTo(2);
		assertThat(commitProbe.committed).containsExactly(login.userId());
	}

	@Test
	@Verification("auth-055")
	@DisplayName("5회 안에 겹치지 않는 닉네임을 만들지 못하면 등록이 실패하고 사용자가 늘지 않는다")
	void 다섯_번_모두_겹치면_등록이_실패한다() {
		String taken = authService.loginByCode(AnonymousKeyFixture.unique("nick-exhaust-taken")).nickname();
		doReturn(taken).when(nicknameGenerator).generate(anyInt());

		assertThatThrownBy(() -> authService.loginByCode(AnonymousKeyFixture.unique("nick-exhaust")))
			.isInstanceOf(CoreException.class)
			.extracting(e -> ((CoreException) e).getErrorType())
			.isEqualTo(ErrorType.INTERNAL_ERROR);
		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("auth-053")
	@DisplayName("서로 다른 익명키가 같은 닉네임을 뽑아 동시에 등록해도 모든 사용자의 닉네임이 다르다")
	void 동시_등록에서도_닉네임이_겹치지_않는다() throws Exception {
		doReturn("겹치는다람쥐0000").when(nicknameGenerator).generate(eq(0));

		List<LoginResult> results = raceDistinctKeys("nick-race");

		assertThat(results).allMatch(LoginResult::newUser);
		assertThat(userRepository.findAll()).extracting(UserEntity::getNickname)
			.hasSize(THREADS)
			.doesNotHaveDuplicates()
			.contains("겹치는다람쥐0000");
	}

	@Test
	@Verification("auth-053")
	@DisplayName("서로 다른 익명키의 등록이 동시에 와도 모든 사용자의 닉네임이 다르다")
	void 동시_등록의_닉네임은_모두_다르다() throws Exception {
		raceDistinctKeys("nick-race-random");

		assertThat(userRepository.findAll()).extracting(UserEntity::getNickname)
			.hasSize(THREADS)
			.doesNotHaveDuplicates();
	}

	private UserEntity storedFor(String key) {
		return userRepository.findByAnonymousKey(key).orElseThrow();
	}

	private List<LoginResult> raceDistinctKeys(String label) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CyclicBarrier gate = new CyclicBarrier(THREADS);
		List<Future<LoginResult>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < THREADS; i++) {
				String key = AnonymousKeyFixture.unique(label + "-" + i);
				futures.add(pool.submit(() -> {
					gate.await(30, TimeUnit.SECONDS);
					return authService.loginByCode(key);
				}));
			}
		} finally {
			pool.shutdown();
		}
		assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
		List<LoginResult> results = new ArrayList<>();
		for (Future<LoginResult> future : futures) {
			results.add(future.get());
		}
		return results;
	}
}
