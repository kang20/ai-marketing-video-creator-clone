package kang20.ytcreator.domain.auth.service;

import kang20.ytcreator.domain.auth.model.AuthUser;
import lombok.RequiredArgsConstructor;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AnonymousKeyService {
	private final AuthUserReader authUserReader;

	@Transactional(readOnly = true)
	public Optional<String> findAnonymousKey(Long userId) {
		return authUserReader.findById(userId).map(AuthUser::anonymousKey);
	}
}
