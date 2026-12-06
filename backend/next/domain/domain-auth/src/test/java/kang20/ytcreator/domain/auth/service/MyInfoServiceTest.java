package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.model.MyInfo;
import kang20.ytcreator.model.auth.UserContext;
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

class MyInfoServiceTest extends ContextTest {

	@Autowired
	private MyInfoService myInfoService;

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
	@Verification("auth-059")
	@DisplayName("내 정보는 자기 닉네임과 처음 등록된 시각을 담는다")
	void 내_정보는_닉네임과_등록_시각을_담는다() {
		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("me"));

		MyInfo info = myInfoService.find(new UserContext(login.userId()));

		assertThat(info.nickname()).isEqualTo(login.nickname());
		assertThat(info.registeredAt()).isEqualTo(userRepository.findById(login.userId()).orElseThrow().getCreatedAt());
	}

	@Test
	@Verification("auth-059")
	@DisplayName("내 정보는 다른 사용자가 아니라 요청한 사용자의 정보다")
	void 내_정보는_요청한_사용자의_것이다() {
		LoginResult mine = authService.loginByCode(AnonymousKeyFixture.unique("me-mine"));
		authService.loginByCode(AnonymousKeyFixture.unique("me-other"));

		MyInfo info = myInfoService.find(new UserContext(mine.userId()));

		assertThat(info.nickname()).isEqualTo(mine.nickname());
	}

	@Test
	@DisplayName("없는 사용자의 내 정보 조회는 401 AUTH_001 로 거부한다")
	void 없는_사용자는_AUTH_001_이다() {
		UserContext ghost = new UserContext(Long.MAX_VALUE);

		assertThatThrownBy(() -> myInfoService.find(ghost))
			.isInstanceOf(CoreException.class)
			.extracting(e -> ((CoreException) e).getErrorType())
			.isEqualTo(ErrorType.UNAUTHORIZED);
	}
}
