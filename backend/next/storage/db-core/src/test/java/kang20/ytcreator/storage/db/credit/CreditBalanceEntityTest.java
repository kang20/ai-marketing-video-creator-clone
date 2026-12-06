package kang20.ytcreator.storage.db.credit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreditBalanceEntityTest {

	private static final Long USER_ID = 42L;

	@Test
	@DisplayName("잔고는 사용자 식별자로 0 에서 연다")
	void 잔고는_0에서_연다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);

		assertThat(balance)
			.extracting(CreditBalanceEntity::getUserId, CreditBalanceEntity::getBalance)
			.containsExactly(USER_ID, 0L);
	}

	@Test
	@DisplayName("가입 지급으로 열면 잔고는 여는 잔고 0 에 지급 개수를 더한 값이다")
	void 가입_지급으로_열면_지급_개수만큼이다() {
		CreditBalanceEntity balance = CreditBalanceEntity.signup(USER_ID, 3L);

		assertThat(balance)
			.extracting(CreditBalanceEntity::getUserId, CreditBalanceEntity::getBalance)
			.containsExactly(USER_ID, CreditBalanceEntity.OPENING_BALANCE + 3L);
	}

	@Test
	@Verification("credit-034")
	@DisplayName("가입 지급으로 열어도 음수 잔고는 만들 수 없다")
	void 가입_지급으로_음수_잔고를_열_수_없다() {
		ThrowingCallable open = () -> CreditBalanceEntity.signup(USER_ID, -1L);

		assertThatThrownBy(open).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("사용자 식별자 없이는 잔고를 열 수 없다")
	void 사용자_식별자는_필수다() {
		ThrowingCallable open = () -> CreditBalanceEntity.open(null);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("credit-029")
	@DisplayName("잔고에 더한 만큼 잔고가 오른다")
	void 더한_만큼_오른다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);

		balance.plus(3L);

		assertThat(balance.getBalance()).isEqualTo(3L);
	}

	@Test
	@Verification("credit-034")
	@DisplayName("음수 잔량은 만들 수 없다")
	void 결과가_음수면_더할_수_없다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);

		ThrowingCallable negative = () -> balance.plus(-1L);

		assertThatThrownBy(negative).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("credit-034")
	@DisplayName("비어 있는 잔량은 만들 수 없다")
	void 빈_값은_더할_수_없다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);

		ThrowingCallable empty = () -> balance.plus(null);

		assertThatThrownBy(empty).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("credit-035")
	@DisplayName("0 은 유효한 잔량이다")
	void 영_허용() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);
		balance.plus(2L);

		balance.plus(-2L);

		assertThat(balance.getBalance()).isZero();
	}

	@Test
	@Verification("credit-013")
	@DisplayName("결과가 음수라 실패해도 잔고는 그대로다")
	void 실패한_더하기는_잔고를_바꾸지_않는다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);
		balance.plus(2L);

		assertThatThrownBy(() -> balance.plus(-3L)).isInstanceOf(IllegalArgumentException.class);

		assertThat(balance.getBalance()).isEqualTo(2L);
	}

	@Test
	@Verification("credit-029")
	@DisplayName("잔고에서 뺀 만큼 잔고가 줄어든다")
	void 뺀_만큼_줄어든다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);
		balance.plus(3L);

		balance.minus(1L);

		assertThat(balance.getBalance()).isEqualTo(2L);
	}

	@Test
	@Verification("credit-013")
	@DisplayName("결과가 음수가 되도록 뺄 수 없다")
	void 결과가_음수면_뺄_수_없다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);

		ThrowingCallable negative = () -> balance.minus(1L);

		assertThatThrownBy(negative).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("credit-013")
	@DisplayName("결과가 음수라 빼기에 실패해도 잔고는 그대로다")
	void 실패한_빼기는_잔고를_바꾸지_않는다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);
		balance.plus(1L);

		assertThatThrownBy(() -> balance.minus(2L)).isInstanceOf(IllegalArgumentException.class);

		assertThat(balance.getBalance()).isEqualTo(1L);
	}

	@Test
	@Verification("credit-030")
	@DisplayName("잔고가 양 이상이면 그 양을 감당한다")
	void 잔고가_양_이상이면_감당한다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);
		balance.plus(1L);

		boolean covered = balance.covers(1L);

		assertThat(covered).isTrue();
	}

	@Test
	@Verification("credit-030")
	@DisplayName("잔고가 양보다 적으면 그 양을 감당하지 못한다")
	void 잔고가_양보다_적으면_감당하지_못한다() {
		CreditBalanceEntity balance = CreditBalanceEntity.open(USER_ID);

		boolean covered = balance.covers(1L);

		assertThat(covered).isFalse();
	}

	@Test
	@Verification("credit-031")
	@DisplayName("잔고 행의 공개 행위는 잔고를 더하는 plus · 빼는 minus · 감당 여부 covers 뿐이다")
	void 공개_행위는_plus_minus_covers_뿐이다() {
		List<Method> declared = Arrays.asList(CreditBalanceEntity.class.getDeclaredMethods());

		assertThat(declared)
			.filteredOn(method -> Modifier.isPublic(method.getModifiers()))
			.filteredOn(method -> !Modifier.isStatic(method.getModifiers()))
			.extracting(Method::getName)
			.allMatch(name -> name.startsWith("get") || Set.of("plus", "minus", "covers").contains(name));
	}

	@Test
	@Verification("credit-031")
	@DisplayName("잔고 행은 공개 생성자 없이 여는 메서드로만 만든다")
	void 잔고_행은_여는_메서드로만_만든다() {
		Constructor<?>[] constructors = CreditBalanceEntity.class.getDeclaredConstructors();

		assertThat(constructors).noneMatch(constructor -> Modifier.isPublic(constructor.getModifiers()));
	}
}
