package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminTargetFixture;
import kang20.ytcreator.domain.admin.model.AdminUser;
import kang20.ytcreator.domain.admin.model.AdminUserSearch;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.auth.RefreshTokenEntity;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminUserServiceTest extends ContextTest {

	private static final Long MISSING = Long.MAX_VALUE;

	@Autowired
	private AdminUserService userService;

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
	@Verification("admin-036")
	@DisplayName("닉네임으로 찾으면 그 닉네임의 사용자 식별자 · 닉네임 · 가입 시각을 돌려준다")
	void 닉네임으로_찾는다() {
		UserEntity user = AdminTargetFixture.user(userRepository);
		AdminTargetFixture.user(userRepository);

		AdminUser found = findByNickname(user.getNickname());

		assertThat(found).extracting(AdminUser::userId, AdminUser::nickname)
			.containsExactly(user.getId(), user.getNickname());
		assertThat(found.registeredAt()).isEqualTo(reload(user).getCreatedAt());
	}

	@Test
	@Verification("admin-037")
	@DisplayName("사용자 식별자로 찾으면 그 사용자를 돌려준다")
	void 사용자_식별자로_찾는다() {
		UserEntity user = AdminTargetFixture.user(userRepository);
		AdminTargetFixture.user(userRepository);

		AdminUser found = findById(user.getId());

		assertThat(found).extracting(AdminUser::userId, AdminUser::nickname, AdminUser::registeredAt)
			.containsExactly(user.getId(), user.getNickname(), reload(user).getCreatedAt());
	}

	@Test
	@Verification("admin-038")
	@DisplayName("최근 접속 시각은 그 사용자에게 마지막으로 발급한 refresh 토큰의 발급 시각이다")
	void 최근_접속_시각은_마지막_refresh_발급_시각이다() {
		UserEntity user = AdminTargetFixture.user(userRepository);
		Long other = AdminTargetFixture.user(userRepository).getId();
		issueRefresh(user.getId(), "first");
		RefreshTokenEntity last = issueRefresh(user.getId(), "last");
		issueRefresh(other, "other");

		AdminUser found = findById(user.getId());

		assertThat(found.lastAccessedAt()).isEqualTo(refreshTokenRepository.findById(last.getId()).orElseThrow().getCreatedAt());
	}

	@Test
	@Verification("admin-038")
	@DisplayName("닉네임으로 찾아도 최근 접속 시각은 마지막 refresh 토큰의 발급 시각이다")
	void 닉네임으로_찾아도_최근_접속_시각이_있다() {
		UserEntity user = AdminTargetFixture.user(userRepository);
		RefreshTokenEntity last = issueRefresh(user.getId(), "only");

		AdminUser found = findByNickname(user.getNickname());

		assertThat(found.lastAccessedAt()).isEqualTo(refreshTokenRepository.findById(last.getId()).orElseThrow().getCreatedAt());
	}

	@Test
	@Verification("admin-039")
	@DisplayName("refresh 토큰을 발급한 적이 없는 사용자의 최근 접속 시각은 비어 있다")
	void 발급한_적_없으면_최근_접속_시각이_비어_있다() {
		UserEntity user = AdminTargetFixture.user(userRepository);

		AdminUser found = findById(user.getId());

		assertThat(found.lastAccessedAt()).isNull();
	}

	@Test
	@Verification("admin-040")
	@DisplayName("없는 닉네임으로 찾으면 ADMIN_003 이다")
	void 없는_닉네임은_ADMIN_003_이다() {
		AdminTargetFixture.user(userRepository);

		ThrowingCallable find = () -> findByNickname("없는닉네임");

		assertUserNotFound(find);
	}

	@Test
	@Verification("admin-040")
	@DisplayName("없는 사용자 식별자로 찾으면 ADMIN_003 이다")
	void 없는_사용자_식별자는_ADMIN_003_이다() {
		ThrowingCallable find = () -> findById(MISSING);

		assertUserNotFound(find);
	}

	@Test
	@Verification("admin-060")
	@DisplayName("사용자 찾기 결과에 익명키가 없다")
	void 사용자_찾기_결과에_익명키가_없다() {
		UserEntity user = AdminTargetFixture.user(userRepository);

		AdminUser found = findById(user.getId());

		List<String> components = Arrays.stream(AdminUser.class.getRecordComponents()).map(c -> c.getName()).toList();
		assertThat(components).containsExactly("userId", "nickname", "registeredAt", "lastAccessedAt");
		assertThat(found.toString()).doesNotContain(user.getAnonymousKey());
	}

	@Test
	@DisplayName("사용자 식별자와 닉네임을 함께 주면 COMMON_001 이다")
	void 찾는_조건이_둘이면_COMMON_001_이다() {
		UserEntity user = AdminTargetFixture.user(userRepository);

		ThrowingCallable both = () -> userService.find(new AdminUserSearch(user.getId(), user.getNickname()));

		assertErrorType(both, ErrorType.INVALID_REQUEST);
	}

	@Test
	@DisplayName("사용자 식별자도 닉네임도 없으면 COMMON_001 이다")
	void 찾는_조건이_없으면_COMMON_001_이다() {
		ThrowingCallable neither = () -> userService.find(new AdminUserSearch(null, " "));

		assertErrorType(neither, ErrorType.INVALID_REQUEST);
	}

	private AdminUser findById(Long userId) {
		return userService.find(new AdminUserSearch(userId, null));
	}

	private AdminUser findByNickname(String nickname) {
		return userService.find(new AdminUserSearch(null, nickname));
	}

	private UserEntity reload(UserEntity user) {
		return userRepository.findById(user.getId()).orElseThrow();
	}

	private RefreshTokenEntity issueRefresh(Long userId, String label) {
		return refreshTokenRepository.saveAndFlush(new RefreshTokenEntity(userId,
			"hash-" + label + "-" + AdminTargetFixture.newKey(), LocalDateTime.now().plusDays(30)));
	}

	private static void assertUserNotFound(ThrowingCallable call) {
		assertErrorType(call, ErrorType.ADMIN_USER_NOT_FOUND);
	}

	private static void assertErrorType(ThrowingCallable call, ErrorType type) {
		assertThat(catchThrowable(call)).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(type));
	}
}
