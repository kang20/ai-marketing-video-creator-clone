package kang20.ytcreator.storage.db.admin;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import kang20.ytcreator.storage.db.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "admin_permissions",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_admin_permissions_account_id_feature", columnNames = {"account_id", "feature"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminPermissionEntity extends BaseEntity {

	private static final int FEATURE_LENGTH = 100;

	@Column(name = "account_id", nullable = false, updatable = false)
	private Long accountId;

	@Column(name = "feature", nullable = false, updatable = false, length = FEATURE_LENGTH)
	private String feature;

	@Column(name = "enabled", nullable = false)
	private boolean enabled;

	public AdminPermissionEntity(Long accountId, String feature) {
		this.accountId = requireNonNull(accountId);
		this.feature = requireNonNull(feature);
		this.enabled = true;
	}

	public void enable() {
		this.enabled = true;
	}

	public void disable() {
		this.enabled = false;
	}
}
