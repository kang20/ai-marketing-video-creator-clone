package kang20.ytcreator.storage.db.admin;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.storage.db.BaseEntity;
import kang20.ytcreator.storage.db.EnumColumns;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "admin_accounts",
	uniqueConstraints = @UniqueConstraint(name = "uk_admin_accounts_key_hash", columnNames = "key_hash")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAccountEntity extends BaseEntity {

	private static final int NAME_LENGTH = 50;

	private static final int GRADE_LENGTH = 20;

	private static final int KEY_HASH_LENGTH = 64;

	@Column(name = "name", nullable = false, updatable = false, length = NAME_LENGTH)
	private String name;

	@Column(name = "grade", nullable = false, length = GRADE_LENGTH)
	private String grade;

	@Column(name = "key_hash", nullable = false, length = KEY_HASH_LENGTH)
	private String keyHash;

	public AdminAccountEntity(String name, AdminGrade grade, String keyHash) {
		this.name = requireNonNull(name);
		this.grade = requireNonNull(grade).name();
		this.keyHash = requireNonNull(keyHash);
	}

	public void changeGrade(AdminGrade grade) {
		this.grade = requireNonNull(grade).name();
	}

	public void replaceKeyHash(String keyHash) {
		this.keyHash = requireNonNull(keyHash);
	}

	public AdminGrade getGrade() {
		return EnumColumns.valueOf(AdminGrade.class, grade);
	}
}
