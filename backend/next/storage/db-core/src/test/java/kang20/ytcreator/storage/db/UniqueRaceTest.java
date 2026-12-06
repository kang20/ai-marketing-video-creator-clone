package kang20.ytcreator.storage.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;
import java.util.function.Supplier;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;

class UniqueRaceTest {

	private static final String WON = "won";
	private static final String SETTLED = "settled";

	@Test
	@DisplayName("삽입이 성공하면 그 결과를 그대로 돌려준다 — 재조회하지 않는다")
	void 승자() {
		Supplier<String> attempt = () -> WON;

		String result = UniqueRace.firstWriterWins(attempt, settleMustNotRun(), "ctx");

		assertThat(result).isEqualTo(WON);
	}

	@Test
	@DisplayName("UNIQUE 위반이면 승자 행으로 결과를 만든다")
	void 패자는_승자에게_맞춘다() {
		DataIntegrityViolationException unique = violation(ConstraintKind.UNIQUE);

		String result = UniqueRace.firstWriterWins(throwing(unique), () -> Optional.of(SETTLED), "ctx");

		assertThat(result).isEqualTo(SETTLED);
	}

	@Test
	@DisplayName("UNIQUE 위반이 아니면 그대로 터뜨린다 — 승자 재조회를 시도하지 않는다")
	void 경쟁이_아닌_위반은_삼키지_않는다() {
		DataIntegrityViolationException notNull = violation(ConstraintKind.NOT_NULL);

		ThrowingCallable race = () -> UniqueRace.firstWriterWins(throwing(notNull), settleMustNotRun(), "ctx");

		assertRethrown(race, notNull);
	}

	@Test
	@DisplayName("제약 종류를 알 수 없으면 경쟁으로 보지 않는다")
	void 판정_근거가_없으면_경쟁이_아니다() {
		DataIntegrityViolationException opaque =
			new DataIntegrityViolationException("정체 불명", new IllegalStateException("원인 불명"));

		ThrowingCallable race = () -> UniqueRace.firstWriterWins(throwing(opaque), () -> Optional.of(SETTLED), "ctx");

		assertRethrown(race, opaque);
	}

	@Test
	@DisplayName("UNIQUE 위반인데 승자 행이 없으면 판정 불가로 원래 예외를 던진다")
	void 판정_불가() {
		DataIntegrityViolationException lost = violation(ConstraintKind.UNIQUE);

		ThrowingCallable race = () -> UniqueRace.firstWriterWins(throwing(lost), Optional::empty, "ctx");

		assertRethrown(race, lost);
	}

	@Test
	@DisplayName("원인 체인에 제약 예외가 없는 무결성 위반(NOT NULL·길이 초과)은 경쟁으로 읽지 않는다")
	void 제약_예외가_없는_무결성_위반은_경쟁이_아니다() {
		DataIntegrityViolationException notNull = jdbcNotNullViolation();

		boolean unique = UniqueRace.isUniqueViolation(notNull);

		assertThat(unique).isFalse();
	}

	@Test
	@DisplayName("원인이 아예 없는 무결성 위반도 경쟁으로 읽지 않는다")
	void 원인이_없는_무결성_위반은_경쟁이_아니다() {
		DataIntegrityViolationException bare =
			new DataIntegrityViolationException("Data too long for column 'title'");

		boolean unique = UniqueRace.isUniqueViolation(bare);

		assertThat(bare).hasNoCause();
		assertThat(unique).isFalse();
	}

	@Test
	@DisplayName("제약 예외 없는 무결성 위반은 재조회 없이 그대로 던진다")
	void 판정_근거가_없으면_삼키지_않는다() {
		DataIntegrityViolationException notNull = jdbcNotNullViolation();

		ThrowingCallable race = () -> UniqueRace.firstWriterWins(throwing(notNull), settleMustNotRun(), "ctx");

		assertRethrown(race, notNull);
	}

	@ParameterizedTest
	@ValueSource(strings = {"uk_orders_order_id", "uk_credit_balance_user_id"})
	@DisplayName("제약 이름과 무관하게 UNIQUE 위반이면 접는다")
	void 이름을_보지_않는다(String constraintName) {
		DataIntegrityViolationException unique = named(ConstraintKind.UNIQUE, constraintName);

		String result = UniqueRace.firstWriterWins(throwing(unique), () -> Optional.of(SETTLED), "ctx");

		assertThat(result).isEqualTo(SETTLED);
	}

	private static void assertRethrown(ThrowingCallable race, DataIntegrityViolationException original) {
		assertThatThrownBy(race).isSameAs(original);
	}

	private static Supplier<String> throwing(DataIntegrityViolationException e) {
		return () -> {
			throw e;
		};
	}

	private static Supplier<Optional<String>> settleMustNotRun() {
		return () -> {
			throw new AssertionError();
		};
	}

	private static DataIntegrityViolationException jdbcNotNullViolation() {
		return new DataIntegrityViolationException(
			"Column 'user_id' cannot be null",
			new SQLIntegrityConstraintViolationException("Column 'user_id' cannot be null", "23502", 1048));
	}

	private static DataIntegrityViolationException violation(ConstraintKind kind) {
		return named(kind, "uk_test");
	}

	private static DataIntegrityViolationException named(ConstraintKind kind, String constraintName) {
		return new DataIntegrityViolationException("제약 위반",
			new ConstraintViolationException("제약 위반", new SQLException("sql"), kind, constraintName));
	}
}
