package kang20.ytcreator.domain.admin.service;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.admin.model.AdminUser;
import kang20.ytcreator.domain.admin.model.AdminUserSearch;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.auth.RefreshTokenEntity;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserService {

	private final AdminUserReader userReader;

	private final RefreshTokenRepository refreshTokenRepository;

	@Transactional(readOnly = true)
	public AdminUser find(AdminUserSearch search) {
		if (search.isByUserId()) {
			return toAdminUser(userReader.findById(search.userId()));
		}
		if (search.isByNickname()) {
			return toAdminUser(userReader.findByNickname(search.nickname()));
		}
		throw new CoreException(ErrorType.INVALID_REQUEST);
	}

	@Transactional
	public void forceRelogin(Long userId) {
		userReader.findById(userId);
		int revoked = refreshTokenRepository.revokeAllByUserId(userId, LocalDateTime.now());
		log.info("[admin] 사용자의 refresh 토큰을 모두 폐기했다 — 다시 로그인해야 한다. userId={}, revoked={}",
			userId, revoked);
	}

	private AdminUser toAdminUser(UserEntity user) {
		LocalDateTime lastAccessedAt = refreshTokenRepository.findFirstByUserIdOrderByIdDesc(user.getId())
			.map(RefreshTokenEntity::getCreatedAt)
			.orElse(null);
		return new AdminUser(user.getId(), user.getNickname(), user.getCreatedAt(), lastAccessedAt);
	}
}
