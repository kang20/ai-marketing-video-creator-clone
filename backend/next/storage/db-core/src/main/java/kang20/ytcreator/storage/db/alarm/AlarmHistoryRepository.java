package kang20.ytcreator.storage.db.alarm;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlarmHistoryRepository extends JpaRepository<AlarmHistoryEntity, Long> {

	Optional<AlarmHistoryEntity> findBySubjectAndNotice(String subject, String notice);

	boolean existsBySubjectAndNotice(String subject, String notice);
}
