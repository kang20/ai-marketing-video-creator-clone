package kang20.ytcreator.storage.db.admin;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface AdminAccountRepository extends JpaRepository<AdminAccountEntity, Long> {

	Optional<AdminAccountEntity> findByKeyHash(String keyHash);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	List<AdminAccountEntity> findWithLockByGrade(String grade);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<AdminAccountEntity> findWithLockById(Long id);
}
