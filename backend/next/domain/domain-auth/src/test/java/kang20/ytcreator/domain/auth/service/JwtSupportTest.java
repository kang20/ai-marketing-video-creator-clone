package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import io.jsonwebtoken.security.WeakKeyException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class JwtSupportTest {

	private static final String SECRET = "unit-test-hs256-secret-0123456789abcdef";

	private static final String FORGED_SECRET = "forged-hs256-secret-0123456789abcdef!!";

	private static final Long USER = 42L;

	private final JwtSupport jwtSupport = new JwtSupport(SECRET);

	@Test
	@Verification("auth-017")
	@DisplayName("발급한 토큰을 파싱하면 같은 userId 가 돌아온다")
	void 발급한_토큰은_같은_userId_로_파싱된다() {
		String token = jwtSupport.issue(USER);

		UserContext parsed = jwtSupport.parse(token);

		assertThat(parsed.userId()).isEqualTo(USER);
	}

	@Test
	@Verification("auth-017")
	@DisplayName("발급한 토큰은 빈 문자열이 아니다")
	void 발급한_토큰은_비어_있지_않다() {
		String token = jwtSupport.issue(USER);

		assertThat(token).isNotBlank();
	}

	@Test
	@Verification("auth-062")
	@DisplayName("발급한 access 의 클레임은 사용자 식별자와 발급 · 만료 시각뿐이고 권한 값이 없다")
	void access_에는_사용자_식별자만_있다() {
		String token = jwtSupport.issue(USER);

		Claims claims = claimsOf(token);

		assertThat(claims.keySet()).containsExactlyInAnyOrder("sub", "iat", "exp");
	}

	@Test
	@Verification("auth-037")
	@DisplayName("권한 클레임이 실린 이전 access 도 사용자 식별자로 읽는다")
	void 이전_access_의_권한_클레임은_읽지_않는다() {
		String token = signedBy(SECRET, "42", "ADMIN");

		UserContext parsed = jwtSupport.parse(token);

		assertThat(parsed).isEqualTo(new UserContext(USER));
	}

	@Test
	@Verification("auth-020")
	@DisplayName("access 토큰 만료 시각은 발급 +30분이다")
	void 만료는_발급_30분_뒤다() {
		String token = jwtSupport.issue(USER);

		Claims claims = claimsOf(token);

		assertThat(Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()))
			.isEqualTo(Duration.ofMinutes(30));
	}

	@Test
	@Verification("auth-039")
	@DisplayName("만료 시각이 지난 토큰은 ExpiredJwtException 이다 — AUTH_004 축")
	void 만료된_토큰은_거부된다() {
		String token = expiredToken();

		ThrowingCallable parse = () -> jwtSupport.parse(token);

		assertThatThrownBy(parse).isInstanceOf(ExpiredJwtException.class);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("다른 키로 서명한 토큰은 SignatureException 으로 거부된다 — AUTH_002 축")
	void 다른_키_서명은_거부된다() {
		String forged = forgedToken();

		ThrowingCallable parse = () -> jwtSupport.parse(forged);

		assertThatThrownBy(parse).isInstanceOf(SignatureException.class);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("본문을 변조한 토큰도 거부된다")
	void 본문_변조는_거부된다() {
		String[] parts = jwtSupport.issue(USER).split("\\.");
		String tampered = parts[0] + ".eyJzdWIiOiI5OTkifQ." + parts[2];

		ThrowingCallable parse = () -> jwtSupport.parse(tampered);

		assertThatThrownBy(parse).isInstanceOf(JwtException.class);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("JWT 형식이 아닌 값과 빈 값은 파싱 단계에서 거부된다")
	void 형식이_아닌_값은_거부된다() {
		String notJwt = "not-a-jwt";

		ThrowingCallable parse = () -> jwtSupport.parse(notJwt);

		assertThatThrownBy(parse).isInstanceOf(JwtException.class);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("빈 값은 파싱 단계에서 IllegalArgumentException 으로 거부된다")
	void 빈_값은_거부된다() {
		String empty = "";

		ThrowingCallable parse = () -> jwtSupport.parse(empty);

		assertThatThrownBy(parse).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("서명이 유효해도 sub 가 숫자가 아니면 MalformedJwtException 이다")
	void sub_가_숫자가_아니면_거부한다() {
		String alien = signedBy(SECRET, "not-a-number", null);

		ThrowingCallable parse = () -> jwtSupport.parse(alien);

		assertThatThrownBy(parse).isInstanceOf(MalformedJwtException.class);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = {"", "   "})
	@Verification("auth-021")
	@DisplayName("서명 키가 비어 있으면 생성 자체가 실패한다 — fail-fast")
	void 빈_키는_생성이_실패한다(String missing) {
		ThrowingCallable create = () -> new JwtSupport(missing);

		assertThatThrownBy(create)
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("auth.jwt.secret");
	}

	@Test
	@DisplayName("32바이트 미만의 약한 키도 생성이 실패한다")
	void 약한_키는_생성이_실패한다() {
		String weak = "too-short-key";

		ThrowingCallable create = () -> new JwtSupport(weak);

		assertThatThrownBy(create).isInstanceOf(WeakKeyException.class);
	}

	@Test
	@Verification("auth-039")
	@DisplayName("verify 는 만료를 AUTH_004 로 번역한다 — 프론트가 갱신할지 재로그인할지 여기서 갈린다")
	void verify_는_만료를_AUTH_004_로_번역한다() {
		String token = expiredToken();

		ThrowingCallable verify = () -> jwtSupport.verify(token);

		assertErrorType(verify, ErrorType.TOKEN_EXPIRED);
	}

	@Test
	@Verification({"auth-037", "auth-038"})
	@DisplayName("verify 는 위조·형식 불량·빈 토큰을 AUTH_002 로 번역하고, 정상 토큰은 요청자로 돌려준다")
	void verify_는_위조_토큰을_AUTH_002_로_번역한다() {
		String forged = forgedToken();

		ThrowingCallable verify = () -> jwtSupport.verify(forged);

		assertErrorType(verify, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("verify 는 JWT 형식이 아닌 토큰을 AUTH_002 로 번역한다")
	void verify_는_형식_불량을_AUTH_002_로_번역한다() {
		String notJwt = "not-a-jwt";

		ThrowingCallable verify = () -> jwtSupport.verify(notJwt);

		assertErrorType(verify, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("verify 는 빈 토큰을 AUTH_002 로 번역한다")
	void verify_는_빈_토큰을_AUTH_002_로_번역한다() {
		String empty = "";

		ThrowingCallable verify = () -> jwtSupport.verify(empty);

		assertErrorType(verify, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification("auth-038")
	@DisplayName("verify 는 sub 가 숫자가 아닌 토큰을 AUTH_002 로 번역한다")
	void verify_는_숫자가_아닌_sub_를_AUTH_002_로_번역한다() {
		String alien = signedBy(SECRET, "not-a-number", null);

		ThrowingCallable verify = () -> jwtSupport.verify(alien);

		assertErrorType(verify, ErrorType.INVALID_TOKEN);
	}

	@Test
	@Verification({"auth-037", "auth-048"})
	@DisplayName("verify 는 정상 토큰을 사용자 식별자를 담은 요청자로 돌려준다")
	void verify_는_정상_토큰을_사용자_식별자로_돌려준다() {
		String token = jwtSupport.issue(USER);

		UserContext user = jwtSupport.verify(token);

		assertThat(user).isEqualTo(new UserContext(USER));
	}

	private String forgedToken() {
		return new JwtSupport(FORGED_SECRET).issue(USER);
	}

	private String expiredToken() {
		Instant issuedAt = Instant.now().minus(Duration.ofMinutes(31));
		return Jwts.builder()
			.subject(String.valueOf(USER))
			.issuedAt(Date.from(issuedAt))
			.expiration(Date.from(issuedAt.plus(Duration.ofMinutes(30))))
			.signWith(keyOf(SECRET), Jwts.SIG.HS256)
			.compact();
	}

	private Claims claimsOf(String token) {
		return Jwts.parser()
			.verifyWith(keyOf(SECRET))
			.build()
			.parseSignedClaims(token)
			.getPayload();
	}

	private static SecretKey keyOf(String secret) {
		return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}

	private String signedBy(String secret, String subject, String role) {
		Instant now = Instant.now();
		var builder = Jwts.builder()
			.subject(subject)
			.issuedAt(Date.from(now))
			.expiration(Date.from(now.plus(Duration.ofMinutes(5))))
			.signWith(keyOf(secret), Jwts.SIG.HS256);
		if (role != null) {
			builder.claim("role", role);
		}
		return builder.compact();
	}

	private static void assertErrorType(ThrowingCallable call, ErrorType expected) {
		assertThatThrownBy(call)
			.isInstanceOf(CoreException.class)
			.extracting(thrown -> ((CoreException) thrown).getErrorType())
			.isEqualTo(expected);
	}
}
