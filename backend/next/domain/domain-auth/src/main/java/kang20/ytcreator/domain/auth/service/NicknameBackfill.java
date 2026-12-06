package kang20.ytcreator.domain.auth.service;

import kang20.ytcreator.storage.db.auth.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NicknameBackfill {

	private final UserRepository userRepository;
	private final UserWriter userWriter;
	private final NicknameGenerator nicknameGenerator;

	@EventListener(ApplicationReadyEvent.class)
	public void onReady() {
		int filled = fillMissing();
		if (filled > 0) {
			log.info("[auth] 닉네임이 없던 사용자 {}명에게 닉네임을 채웠다", filled);
		}
	}

	public int fillMissing() {
		int filled = 0;
		for (Long userId : userRepository.findIdsWithoutNickname()) {
			if (fill(userId)) {
				filled++;
			}
		}
		return filled;
	}

	private boolean fill(Long userId) {
		for (int attempt = 0; attempt < NicknameGenerator.MAX_ATTEMPTS; attempt++) {
			try {
				return userWriter.fillNickname(userId, nicknameGenerator.generate(attempt));
			} catch (DataIntegrityViolationException e) {
				log.warn("[auth] 채울 닉네임이 겹쳐 다시 만든다. userId={}, attempt={}", userId, attempt + 1);
			}
		}
		log.error("[auth] 겹치지 않는 닉네임을 만들지 못해 채우지 못했다. userId={}", userId);
		return false;
	}
}
