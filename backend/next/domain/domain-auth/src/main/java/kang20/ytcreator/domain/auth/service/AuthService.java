package kang20.ytcreator.domain.auth.service;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import kang20.ytcreator.domain.auth.model.AuthUser;
import kang20.ytcreator.domain.auth.model.ExchangeResult;
import kang20.ytcreator.domain.auth.model.ExchangeResult.Outcome;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.model.RefreshToken;
import kang20.ytcreator.domain.auth.model.TokenPair;
import kang20.ytcreator.model.auth.AnonymousKeyFormat;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.error.RetryAfter;
import kang20.ytcreator.storage.db.auth.RefreshTokenEntity;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {
	private final AuthUserReader authUserReader;
	private final UserWriter userWriter;
	private final RefreshTokenRepository refreshTokenRepository;
	private final RefreshTokenWriter refreshTokenWriter;
	private final JwtSupport jwtSupport;
	private final NicknameGenerator nicknameGenerator;
	private final TossAnonymousKeyClient tossAnonymousKeyClient;

	public LoginResult loginByCode(String code) {
		if (!StringUtils.hasText(code)) {
			throw new CoreException(ErrorType.INVALID_REQUEST);
		}
		return issue(findOrRegister(exchange(code)));
	}

	public LoginResult loginByAnonymousKey(String anonymousKey) {
		return issue(findExisting(anonymousKey));
	}

	public TokenPair refresh(String refreshToken) {
		var tokenHash = refreshTokenWriter.hash(refreshToken);

		var currentRefreshToken = refreshTokenRepository.findByTokenHash(tokenHash)
			.map(AuthService::toRefreshToken)
			.orElseThrow(() -> new CoreException(ErrorType.INVALID_REFRESH_TOKEN));

		var now = LocalDateTime.now();

		if (currentRefreshToken.isRevoked()) {
			refreshTokenWriter.revokeAllByUserId(currentRefreshToken.userId(), now);
			throw new CoreException(ErrorType.INVALID_REFRESH_TOKEN);
		}
		if (currentRefreshToken.isExpired(now)) {
			throw new CoreException(ErrorType.INVALID_REFRESH_TOKEN);
		}
		if (refreshTokenWriter.rotate(tokenHash, now) == 0) {
			throw new CoreException(ErrorType.INVALID_REFRESH_TOKEN);
		}

		AuthUser user = authUserReader.findById(currentRefreshToken.userId())
			.orElseThrow(() -> new CoreException(ErrorType.INVALID_REFRESH_TOKEN));

		return new TokenPair(
			jwtSupport.issue(user.id()),
			refreshTokenWriter.issue(currentRefreshToken.userId(), now));
	}

	private LoginResult issue(IdentifiedUser identified) {
		AuthUser user = identified.user();

		var accessToken = jwtSupport.issue(user.id());
		var refreshToken = refreshTokenWriter.issue(user.id(), LocalDateTime.now());

		return LoginResult.of(identified.newUser(), user, accessToken, refreshToken);
	}

	private String exchange(String code) {
		ExchangeResult result = tossAnonymousKeyClient.exchange(code);

		if (result.outcome() == Outcome.INVALID_CODE) {
			throw new CoreException(ErrorType.INVALID_AUTH_CODE);
		}
		if (result.outcome() == Outcome.UNAVAILABLE) {
			throw exchangeUnavailable(result.retryAfterSeconds());
		}
		if (!AnonymousKeyFormat.isValid(result.anonymousKey())) {
			log.error("[auth] 토스가 교환해 준 익명키가 형식을 위반했다 — 로그인 실패로 끝낸다. anonymousKey={}",
				AnonymousKeyFormat.mask(result.anonymousKey()));
			throw exchangeUnavailable(null);
		}
		return result.anonymousKey();
	}

	private static CoreException exchangeUnavailable(Long retryAfterSeconds) {
		if (retryAfterSeconds == null) {
			return new CoreException(ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE);
		}
		return new CoreException(ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE, new RetryAfter(retryAfterSeconds));
	}

	private IdentifiedUser findExisting(String anonymousKey) {
		Optional<AuthUser> existing = authUserReader.findByAnonymousKey(anonymousKey);
		if (existing.isPresent()) {
			return new IdentifiedUser(existing.get(), false);
		}
		if (userWriter.reactivate(anonymousKey)) {
			return reactivated(anonymousKey);
		}
		log.info("[auth] 처음 보는 익명키의 원문 로그인을 거부한다. anonymousKey={}", AnonymousKeyFormat.mask(anonymousKey));
		throw new CoreException(ErrorType.UNKNOWN_ANONYMOUS_KEY);
	}

	private IdentifiedUser findOrRegister(String anonymousKey) {
		Optional<AuthUser> existing = authUserReader.findByAnonymousKey(anonymousKey);
		if (existing.isPresent()) {
			return new IdentifiedUser(existing.get(), false);
		}

		for (int attempt = 0; attempt < NicknameGenerator.MAX_ATTEMPTS; attempt++) {
			try {
				return new IdentifiedUser(userWriter.insert(anonymousKey, nicknameGenerator.generate(attempt)), true);
			} catch (DataIntegrityViolationException e) {
				Optional<IdentifiedUser> settled = settleConflict(anonymousKey);
				if (settled.isPresent()) {
					return settled.get();
				}
				log.warn("[auth] 닉네임이 겹쳐 다시 만든다. anonymousKey={}, attempt={}",
					AnonymousKeyFormat.mask(anonymousKey), attempt + 1);
			}
		}
		log.error("[auth] 겹치지 않는 닉네임을 만들지 못해 등록에 실패했다. anonymousKey={}, attempts={}",
			AnonymousKeyFormat.mask(anonymousKey), NicknameGenerator.MAX_ATTEMPTS);
		throw new CoreException(ErrorType.INTERNAL_ERROR);
	}

	private Optional<IdentifiedUser> settleConflict(String anonymousKey) {
		if (userWriter.reactivate(anonymousKey)) {
			return Optional.of(reactivated(anonymousKey));
		}

		return authUserReader.findByAnonymousKey(anonymousKey).map(winner -> {
			log.warn("[auth] 동시 등록 경쟁에 졌다 — 승자 행으로 수렴한다. anonymousKey={}, userId={}",
				AnonymousKeyFormat.mask(anonymousKey), winner.id());

			return new IdentifiedUser(winner, false);
		});
	}

	private IdentifiedUser reactivated(String anonymousKey) {
		AuthUser reactivated = authUserReader.findByAnonymousKey(anonymousKey).orElseThrow();
		log.info("[auth] 삭제 상태의 사용자를 다시 활성으로 되돌렸다. anonymousKey={}, userId={}",
			AnonymousKeyFormat.mask(anonymousKey), reactivated.id());

		return new IdentifiedUser(reactivated, false);
	}

	private static RefreshToken toRefreshToken(RefreshTokenEntity entity) {
		return new RefreshToken(entity.getId(), entity.getUserId(), entity.getTokenHash(),
			entity.getExpiresAt(), entity.getRevokedAt());
	}

	private record IdentifiedUser(AuthUser user, boolean newUser) {
	}
}
