package kang20.ytcreator.storage.db.admin;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminAuditRepository extends JpaRepository<AdminAuditEntity, Long> {
}
