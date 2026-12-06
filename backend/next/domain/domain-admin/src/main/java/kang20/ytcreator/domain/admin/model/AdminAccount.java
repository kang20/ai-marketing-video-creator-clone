package kang20.ytcreator.domain.admin.model;

import kang20.ytcreator.model.admin.AdminGrade;

public record AdminAccount(Long id, String name, AdminGrade grade) {

	public boolean isMaster() {
		return grade == AdminGrade.MASTER;
	}
}
