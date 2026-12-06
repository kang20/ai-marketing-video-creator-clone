package kang20.ytcreator.domain.auth.service;

import lombok.RequiredArgsConstructor;
import kang20.ytcreator.domain.auth.model.AuthUser;
import java.util.Optional;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthUserReader {

	private final UserRepository userRepository;

	public Optional<AuthUser> findById(Long userId) {
		return userRepository.findById(userId).map(AuthUserReader::toAuthUser);
	}

	public Optional<AuthUser> findByAnonymousKey(String anonymousKey) {
		return userRepository.findByAnonymousKey(anonymousKey).map(AuthUserReader::toAuthUser);
	}

	static AuthUser toAuthUser(UserEntity entity) {
		return new AuthUser(entity.getId(), entity.getAnonymousKey(), entity.getNickname(),
			entity.getCreatedAt());
	}
}
