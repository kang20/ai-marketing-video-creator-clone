package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class NicknameBackfillTest extends ContextTest {

	@MockitoSpyBean
	private NicknameGenerator nicknameGenerator;

	@Autowired
	private NicknameBackfill nicknameBackfill;

	@Autowired
	private AuthService authService;

	@Autowired
	private UserWriter userWriter;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("auth-058")
	@DisplayName("서버가 뜨면 닉네임이 없는 사용자는 같은 형태의 겹치지 않는 닉네임을 받는다")
	void 닉네임이_없는_사용자를_채운다() {
		Long first = withoutNickname("backfill-1");
		Long second = withoutNickname("backfill-2");

		nicknameBackfill.onReady();

		List<String> nicknames = List.of(nicknameOf(first), nicknameOf(second));
		assertThat(nicknames).doesNotHaveDuplicates()
			.allSatisfy(nickname -> assertThat(NicknameGeneratorTest.isNickname(nickname, 4)).isTrue());
	}

	@Test
	@Verification("auth-058")
	@DisplayName("이미 있는 닉네임은 채우기에서 바뀌지 않는다")
	void 이미_있는_닉네임은_바꾸지_않는다() {
		LoginResult kept = authService.loginByCode(AnonymousKeyFixture.unique("backfill-kept"));
		withoutNickname("backfill-missing");

		int filled = nicknameBackfill.fillMissing();

		assertThat(filled).isEqualTo(1);
		assertThat(nicknameOf(kept.userId())).isEqualTo(kept.nickname());
	}

	@Test
	@Verification("auth-058")
	@DisplayName("삭제 상태인 사용자도 닉네임을 채운다")
	void 삭제_상태_사용자도_채운다() {
		Long deleted = withoutNickname("backfill-deleted");
		jdbcTemplate.update("update users set status = 'DELETED' where id = ?", deleted);

		nicknameBackfill.fillMissing();

		assertThat(nicknameOf(deleted)).isNotNull();
	}

	@Test
	@Verification("auth-058")
	@DisplayName("채울 닉네임이 겹치면 숫자를 한 자리 늘려 다시 만든다")
	void 채울_닉네임이_겹치면_다시_만든다() {
		String taken = authService.loginByCode(AnonymousKeyFixture.unique("backfill-taken")).nickname();
		Long missing = withoutNickname("backfill-retry");
		doReturn(taken).when(nicknameGenerator).generate(0);

		nicknameBackfill.fillMissing();

		assertThat(NicknameGeneratorTest.isNickname(nicknameOf(missing), 5)).isTrue();
	}

	@Test
	@DisplayName("5회 모두 겹치면 그 사용자는 비워 두고 채운 수에 넣지 않는다")
	void 다섯_번_모두_겹치면_비워_둔다() {
		String taken = authService.loginByCode(AnonymousKeyFixture.unique("backfill-exhaust-taken")).nickname();
		Long missing = withoutNickname("backfill-exhaust");
		for (int attempt = 0; attempt < NicknameGenerator.MAX_ATTEMPTS; attempt++) {
			doReturn(taken).when(nicknameGenerator).generate(attempt);
		}

		int filled = nicknameBackfill.fillMissing();

		assertThat(filled).isZero();
		assertThat(nicknameOf(missing)).isNull();
	}

	@Test
	@DisplayName("다른 쪽이 먼저 채운 사용자는 덮어쓰지 않는다")
	void 먼저_채워진_사용자는_덮어쓰지_않는다() {
		LoginResult user = authService.loginByCode(AnonymousKeyFixture.unique("backfill-raced"));

		boolean filled = userWriter.fillNickname(user.userId(), "늦게온다람쥐0000");

		assertThat(filled).isFalse();
		assertThat(nicknameOf(user.userId())).isEqualTo(user.nickname());
	}

	private Long withoutNickname(String label) {
		Long userId = authService.loginByCode(AnonymousKeyFixture.unique(label)).userId();
		jdbcTemplate.update("update users set nickname = null where id = ?", userId);
		return userId;
	}

	private String nicknameOf(Long userId) {
		return jdbcTemplate.queryForObject("select nickname from users where id = ?", String.class, userId);
	}
}
