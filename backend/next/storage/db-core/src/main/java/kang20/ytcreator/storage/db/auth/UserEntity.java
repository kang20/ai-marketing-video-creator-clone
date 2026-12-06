package kang20.ytcreator.storage.db.auth;

import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import lombok.Getter;
import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import kang20.ytcreator.storage.db.BaseEntity;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "users",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_users_anonymous_key", columnNames = "anonymous_key"),
		@UniqueConstraint(name = "uk_users_nickname", columnNames = "nickname")
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserEntity extends BaseEntity {

	private static final int ANONYMOUS_KEY_LENGTH = 255;

	private static final int NICKNAME_LENGTH = 30;

	@Column(name = "anonymous_key", nullable = false, length = ANONYMOUS_KEY_LENGTH)
	private String anonymousKey;

	@Column(name = "nickname", length = NICKNAME_LENGTH)
	private String nickname;

	public UserEntity(String anonymousKey, String nickname) {
		this.anonymousKey = requireNonNull(anonymousKey);
		this.nickname = requireNonNull(nickname);
	}
}
