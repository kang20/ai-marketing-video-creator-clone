package kang20.ytcreator.domain.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class JwtSupport {

	private static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(30);

	private final SecretKey key;
	private final JwtParser parser;

	public JwtSupport(@Value("${auth.jwt.secret:}") String secret) {
		if (!StringUtils.hasText(secret)) {
			throw new IllegalStateException(
				"auth.jwt.secret 이 설정되지 않았다 — JWT 서명 키 없이는 기동하지 않는다"
					+ "(fail-fast, auth-design.md §14-2)");
		}
		this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
		this.parser = Jwts.parser()
			.verifyWith(key)
			.build();
	}

	public String issue(Long userId) {
		Instant now = Instant.now();
		return Jwts.builder()
			.subject(String.valueOf(userId))
			.issuedAt(Date.from(now))
			.expiration(Date.from(now.plus(ACCESS_TOKEN_TTL)))
			.signWith(key, Jwts.SIG.HS256)
			.compact();
	}

	public UserContext parse(String accessToken) {
		Claims claims = parser.parseSignedClaims(accessToken).getPayload();
		try {
			return new UserContext(Long.parseLong(claims.getSubject()));
		} catch (NumberFormatException e) {
			throw new MalformedJwtException("sub 클레임이 사용자 식별자가 아니다", e);
		}
	}

	public UserContext verify(String accessToken) {
		try {
			return parse(accessToken);
		} catch (ExpiredJwtException e) {
			throw new CoreException(ErrorType.TOKEN_EXPIRED);
		} catch (JwtException | IllegalArgumentException e) {
			throw new CoreException(ErrorType.INVALID_TOKEN);
		}
	}
}
