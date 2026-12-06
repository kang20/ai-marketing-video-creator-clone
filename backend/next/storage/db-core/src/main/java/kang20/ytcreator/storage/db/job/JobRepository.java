package kang20.ytcreator.storage.db.job;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface JobRepository extends JpaRepository<JobEntity, Long> {

	Optional<JobEntity> findByIdAndUserId(Long id, Long userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<JobEntity> findWithLockById(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<JobEntity> findWithLockByIdAndUserId(Long id, Long userId);

	List<JobEntity> findByUserIdOrderByIdDesc(Long userId);

	long countByUserId(Long userId);

	List<JobEntity> findByProductAndStateAndLastTransitionedAtBefore(String product, String state, LocalDateTime bound);

	List<JobEntity> findByProductAndStateAndLastTransitionedAtBetween(String product, String state,
		LocalDateTime from, LocalDateTime to);
}
