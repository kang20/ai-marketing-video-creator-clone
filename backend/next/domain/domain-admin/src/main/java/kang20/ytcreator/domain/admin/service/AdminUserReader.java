package kang20.ytcreator.domain.admin.service;

import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminUserReader {

	private final UserRepository userRepository;

	public UserEntity findById(Long userId) {
		return userRepository.findById(userId).orElseThrow(AdminUserReader::notFound);
	}

	public UserEntity findByNickname(String nickname) {
		return userRepository.findByNickname(nickname).orElseThrow(AdminUserReader::notFound);
	}

	private static CoreException notFound() {
		return new CoreException(ErrorType.ADMIN_USER_NOT_FOUND);
	}
}
