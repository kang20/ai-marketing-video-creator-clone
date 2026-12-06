package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class AuthTransactionBoundaryTest {

	@Test
	@DisplayName("AuthService.findOrRegister 에는 @Transactional 이 없다 — 있으면 함정 ④")
	void findOrRegister_에는_트랜잭션이_없다() throws Exception {
		Method findOrRegister = AuthService.class.getDeclaredMethod("findOrRegister", String.class);

		assertNotTransactional(findOrRegister);
	}

	@Test
	@DisplayName("AuthService 클래스에는 @Transactional 이 없다 — 클래스 레벨도 메서드에 그대로 걸린다")
	void AuthService_클래스에는_트랜잭션이_없다() {
		Class<AuthService> authService = AuthService.class;

		assertNotTransactional(authService);
	}

	@Test
	@DisplayName("UserWriter.insert 는 기본 전파의 @Transactional 이다 — 호출자에 트랜잭션이 없어 새 트랜잭션으로 돈다")
	void insert_는_기본_전파의_트랜잭션이다() throws Exception {
		Method insert = UserWriter.class.getDeclaredMethod("insert", String.class, String.class);

		Transactional transactional = insert.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}

	@Test
	@DisplayName("AuthService 는 삽입을 직접 하지 않고 UserWriter 를 주입받아 위임한다")
	void 삽입은_UserWriter_에_위임한다() {
		List<Class<?>> fieldTypes = authServiceFieldTypes();

		assertThat(fieldTypes).contains(UserWriter.class);
		assertThat(UserWriter.class).isNotEqualTo(AuthService.class);
	}

	@Test
	@DisplayName("AuthService 에는 삽입 메서드가 없다 — 옮겨오면 self-invocation 으로 REQUIRES_NEW 가 죽는다")
	void AuthService_에는_삽입_메서드가_없다() {
		List<String> methodNames = Arrays.stream(AuthService.class.getDeclaredMethods())
			.map(Method::getName)
			.toList();

		assertThat(methodNames).doesNotContain("insert", "save", "saveAndFlush");
	}

	@ParameterizedTest
	@ValueSource(strings = {"loginByCode", "loginByAnonymousKey", "refresh"})
	@DisplayName("AuthService.login·refresh 에는 @Transactional 이 없다 — §14-3 '트랜잭션 없음'")
	void login_refresh_에는_트랜잭션이_없다(String name) throws Exception {
		Method method = AuthService.class.getDeclaredMethod(name, String.class);

		assertNotTransactional(method);
	}

	@Test
	@DisplayName("RefreshTokenWriter 의 쓰기 메서드는 전부 @Transactional 이다")
	void refresh_writer_쓰기는_전부_트랜잭션이다() throws Exception {
		Method issue = RefreshTokenWriter.class.getDeclaredMethod("issue", Long.class, LocalDateTime.class);
		Method rotate = RefreshTokenWriter.class.getDeclaredMethod("rotate", String.class, LocalDateTime.class);
		Method revokeAll = RefreshTokenWriter.class
			.getDeclaredMethod("revokeAllByUserId", Long.class, LocalDateTime.class);

		assertSpringTransactional(issue);
		assertSpringTransactional(rotate);
		assertSpringTransactional(revokeAll);
	}

	@Test
	@DisplayName("AuthService 는 refresh 쓰기를 RefreshTokenWriter 를 주입받아 위임한다")
	void refresh_쓰기는_RefreshTokenWriter_에_위임한다() {
		List<Class<?>> fieldTypes = authServiceFieldTypes();

		assertThat(fieldTypes).contains(RefreshTokenWriter.class);
	}

	private static List<Class<?>> authServiceFieldTypes() {
		return Arrays.stream(AuthService.class.getDeclaredFields())
			.<Class<?>>map(Field::getType)
			.toList();
	}

	private static void assertSpringTransactional(Method method) {
		assertThat(method.getAnnotation(Transactional.class)).isNotNull();
	}

	private static void assertNotTransactional(AnnotatedElement element) {
		assertThat(element.getAnnotation(Transactional.class)).isNull();
		assertThat(element.getAnnotations())
			.extracting(annotation -> annotation.annotationType().getName())
			.noneMatch(name -> name.endsWith(".Transactional"));
	}
}
