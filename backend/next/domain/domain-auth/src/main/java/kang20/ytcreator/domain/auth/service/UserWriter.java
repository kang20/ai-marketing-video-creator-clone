package kang20.ytcreator.domain.auth.service;

import lombok.RequiredArgsConstructor;
import kang20.ytcreator.domain.auth.model.AuthUser;
import java.time.LocalDateTime;
import kang20.ytcreator.model.auth.UserRegistered;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class UserWriter {

	private final UserRepository userRepository;
	private final ApplicationEventPublisher eventPublisher;

	@Transactional
	public AuthUser insert(String anonymousKey, String nickname) {
		UserEntity saved = userRepository.saveAndFlush(new UserEntity(anonymousKey, nickname));
		eventPublisher.publishEvent(new UserRegistered(saved.getId()));
		return AuthUserReader.toAuthUser(saved);
	}

	@Transactional
	public boolean reactivate(String anonymousKey) {
		return userRepository.reactivate(anonymousKey, LocalDateTime.now()) > 0;
	}

	@Transactional
	public boolean fillNickname(Long userId, String nickname) {
		return userRepository.fillNickname(userId, nickname, LocalDateTime.now()) > 0;
	}
}
