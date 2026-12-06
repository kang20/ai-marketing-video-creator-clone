package kang20.ytcreator.storage.db;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import org.hibernate.annotations.SQLRestriction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.EntityScan;

@Tag("context")
@DataJpaTest(excludeAutoConfiguration = DataJpaRepositoriesAutoConfiguration.class)
@EntityScan(basePackageClasses = BaseEntityTest.class)
class BaseEntityTest {

	@Entity(name = "base_probe")
	@SQLRestriction(BaseEntity.ACTIVE_ONLY)
	static class Probe extends BaseEntity {
		String label;
	}

	@Autowired
	private EntityManager entityManager;

	@Test
	@DisplayName("저장하면 생성·수정 시각이 자동으로 채워진다")
	void 감사_시각이_채워진다() {
		Probe probe = saved();

		assertThat(probe.getCreatedAt()).isNotNull();
		assertThat(probe.getUpdatedAt()).isNotNull();
	}

	@Test
	@DisplayName("수정하면 updatedAt 만 움직인다 — createdAt 이 따라 움직이면 생성 시각을 잃는다")
	void 수정하면_수정_시각만_움직인다() throws InterruptedException {
		Probe probe = saved();
		var createdAt = probe.getCreatedAt();
		var firstUpdatedAt = probe.getUpdatedAt();
		Thread.sleep(5);

		probe.label = "고침";
		entityManager.flush();

		assertThat(probe.getCreatedAt()).isEqualTo(createdAt);
		assertThat(probe.getUpdatedAt()).isAfter(firstUpdatedAt);
	}

	@Test
	@DisplayName("기본키는 Long 이고 저장 전에는 비어 있다 — 0 을 넣으면 새 행이 아닌 것으로 본다")
	void 기본키는_저장_전에_비어_있다() {
		Probe probe = new Probe();

		Long id = probe.getId();

		assertThat(id).isNull();
	}

	@Test
	@DisplayName("저장하면 양수 기본키가 채번된다")
	void 저장하면_기본키가_채번된다() {
		Probe probe = new Probe();

		entityManager.persist(probe);
		entityManager.flush();

		assertThat(probe.getId()).isPositive();
	}

	@Test
	@DisplayName("새 행은 ACTIVE 다")
	void 새_행은_활성이다() {
		Probe probe = saved();

		assertActive(probe);
	}

	@Test
	@DisplayName("delete 는 행을 지우지 않고 DELETED 로 바꾼다 — 조회에서는 빠진다")
	void 삭제는_소프트_삭제다() {
		Probe probe = saved();
		Long id = probe.getId();

		deleteAndClear(probe);

		assertThat(statusOf(id)).isEqualTo("DELETED");
	}

	@Test
	@DisplayName("삭제된 행은 엔티티 조회에서 빠진다")
	void 삭제된_행은_조회에서_빠진다() {
		Probe probe = saved();
		Long id = probe.getId();

		deleteAndClear(probe);

		assertThat(entityManager.find(Probe.class, id)).isNull();
	}

	@Test
	@DisplayName("delete 하면 엔티티가 삭제 상태가 된다")
	void delete_하면_삭제_상태다() {
		Probe probe = saved();

		probe.delete();

		assertDeleted(probe);
	}

	@Test
	@DisplayName("active 는 삭제된 행을 되살린다")
	void active_는_되살린다() {
		Probe probe = saved();
		probe.delete();

		probe.active();

		assertActive(probe);
	}

	private Probe saved() {
		Probe probe = new Probe();
		entityManager.persist(probe);
		entityManager.flush();
		return probe;
	}

	private void deleteAndClear(Probe probe) {
		probe.delete();
		entityManager.flush();
		entityManager.clear();
	}

	private Object statusOf(Long id) {
		return entityManager.createNativeQuery("select status from base_probe where id = " + id).getSingleResult();
	}

	private static void assertActive(Probe probe) {
		assertThat(probe.isActive()).isTrue();
		assertThat(probe.isDeleted()).isFalse();
	}

	private static void assertDeleted(Probe probe) {
		assertThat(probe.isDeleted()).isTrue();
		assertThat(probe.isActive()).isFalse();
	}
}
