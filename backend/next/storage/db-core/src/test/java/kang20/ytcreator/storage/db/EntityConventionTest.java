package kang20.ytcreator.storage.db;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Entity;
import jakarta.persistence.Convert;
import jakarta.persistence.Enumerated;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.SQLRestriction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;

class EntityConventionTest {

	@Test
	@DisplayName("모든 엔티티는 BaseEntity 를 상속한다 — 공통 필드와 소프트 삭제가 빠진 테이블이 생기지 않는다")
	void 모든_엔티티는_BaseEntity_를_상속한다() {
		List<Class<?>> entities = entities();

		assertThat(entities).isNotEmpty().allSatisfy(type ->
			assertThat(BaseEntity.class).isAssignableFrom(type));
	}

	@Test
	@DisplayName("모든 엔티티는 삭제된 행을 조회에서 거른다 — @SQLRestriction 은 상속되지 않아 엔티티마다 붙인다")
	void 모든_엔티티는_삭제_행을_거른다() {
		List<Class<?>> entities = entities();

		assertThat(entities).allSatisfy(type -> {
			SQLRestriction restriction = type.getAnnotation(SQLRestriction.class);
			assertThat(restriction).isNotNull();
			assertThat(restriction.value()).isEqualTo(BaseEntity.ACTIVE_ONLY);
		});
	}

	@Test
	@DisplayName("엔티티는 enum 을 문자열 필드로 저장하고 getter 로 enum 을 돌려준다 — DB enum · CHECK 를 제약 조건으로 쓰지 않는다")
	void enum_은_문자열_필드로_저장한다() {
		List<Field> fields = entities().stream().flatMap(type -> fieldsOf(type).stream()).toList();

		assertThat(fields).noneMatch(field -> field.getType().isEnum());
		assertThat(fields).noneMatch(field -> field.isAnnotationPresent(Enumerated.class)
			|| field.isAnnotationPresent(Convert.class));
	}

	private static List<Field> fieldsOf(Class<?> type) {
		List<Field> fields = new ArrayList<>();
		for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
			fields.addAll(List.of(current.getDeclaredFields()));
		}
		return fields;
	}

	private static List<Class<?>> entities() {
		var scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
		return scanner.findCandidateComponents("kang20.ytcreator.storage.db").stream()
			.map(definition -> ClassUtils.resolveClassName(definition.getBeanClassName(), null))
			.<Class<?>>map(type -> type)
			.toList();
	}
}
