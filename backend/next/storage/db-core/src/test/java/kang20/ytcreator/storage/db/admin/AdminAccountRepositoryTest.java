package kang20.ytcreator.storage.db.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import kang20.ytcreator.model.admin.AdminGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@Tag("context")
@DataJpaTest
class AdminAccountRepositoryTest {

	@Autowired
	private AdminAccountRepository repository;

	@Test
	@DisplayName("키 해시로 운영자 계정을 찾는다")
	void 키_해시로_찾는다() {
		AdminAccountEntity saved = repository.saveAndFlush(
			new AdminAccountEntity("kang", AdminGrade.MASTER, "c".repeat(64)));

		Optional<AdminAccountEntity> found = repository.findByKeyHash("c".repeat(64));

		assertThat(found).map(AdminAccountEntity::getId).contains(saved.getId());
	}

	@Test
	@DisplayName("폐기된 운영자 계정은 키 해시로 찾히지 않는다")
	void 폐기된_계정은_찾히지_않는다() {
		AdminAccountEntity saved = new AdminAccountEntity("gone", AdminGrade.OPERATOR, "d".repeat(64));
		saved.delete();
		repository.saveAndFlush(saved);

		Optional<AdminAccountEntity> found = repository.findByKeyHash("d".repeat(64));

		assertThat(found).isEmpty();
	}

	@Test
	@DisplayName("등급으로 운영자 계정을 잠가 읽는다 — 폐기된 계정은 빠진다")
	void 등급으로_잠가_읽는다() {
		AdminAccountEntity master = repository.saveAndFlush(
			new AdminAccountEntity("m1", AdminGrade.MASTER, "e".repeat(64)));
		repository.saveAndFlush(new AdminAccountEntity("o1", AdminGrade.OPERATOR, "f".repeat(64)));
		AdminAccountEntity revoked = new AdminAccountEntity("m2", AdminGrade.MASTER, "g".repeat(64));
		revoked.delete();
		repository.saveAndFlush(revoked);

		List<AdminAccountEntity> masters = repository.findWithLockByGrade(AdminGrade.MASTER.name());

		assertThat(masters).extracting(AdminAccountEntity::getId).containsExactly(master.getId());
	}
}
