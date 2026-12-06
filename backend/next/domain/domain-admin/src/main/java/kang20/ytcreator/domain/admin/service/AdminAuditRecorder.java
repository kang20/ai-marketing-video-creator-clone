package kang20.ytcreator.domain.admin.service;

import kang20.ytcreator.domain.admin.model.AdminAuditRecord;
import kang20.ytcreator.storage.db.admin.AdminAuditEntity;
import kang20.ytcreator.storage.db.admin.AdminAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AdminAuditRecorder {

	private final AdminAuditRepository auditRepository;

	@Transactional
	public void record(AdminAuditRecord record) {
		auditRepository.save(new AdminAuditEntity(record.accountId(), record.feature(), record.target(),
			record.requestPath(), record.result(), record.httpStatus(), record.reason(), record.clientIp(),
			record.requestedAt()));
	}
}
